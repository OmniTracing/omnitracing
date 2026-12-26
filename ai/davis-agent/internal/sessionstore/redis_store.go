package sessionstore

import (
	"cmp"
	"context"
	"encoding/json"
	"errors"
	"fmt"
	"iter"
	"maps"
	"slices"
	"strings"
	"sync"
	"time"

	"github.com/google/uuid"
	"github.com/omnitracing/omnitracing/ai/davis-agent/internal/config"
	"github.com/redis/go-redis/v9"
	"google.golang.org/adk/v2/session"
)

// NewService constructs a Redis-backed ADK session.Service when Redis is configured,
// or falls back to ADK's built-in InMemoryService for local CLI/unit runs.
func NewService(ctx context.Context, cfg config.RedisConfig) (session.Service, func() error, error) {
	addr := strings.TrimSpace(cfg.Address)
	if addr == "" {
		return session.InMemoryService(), func() error { return nil }, nil
	}

	opts, err := parseRedisOptions(cfg)
	if err != nil {
		return nil, nil, err
	}
	client := redis.NewClient(opts)
	pingCtx, cancel := context.WithTimeout(ctx, 3*time.Second)
	defer cancel()
	if err := client.Ping(pingCtx).Err(); err != nil {
		_ = client.Close()
		return nil, nil, fmt.Errorf("connect redis session store %q: %w", addr, err)
	}

	ttl := time.Duration(cfg.SessionTTLHours) * time.Hour
	return NewRedisService(client, strings.TrimSpace(cfg.KeyPrefix), ttl), client.Close, nil
}

func parseRedisOptions(cfg config.RedisConfig) (*redis.Options, error) {
	addr := strings.TrimSpace(cfg.Address)
	if !strings.HasPrefix(addr, "redis://") && !strings.HasPrefix(addr, "rediss://") {
		return &redis.Options{Addr: addr, Password: cfg.Password, DB: cfg.DB}, nil
	}
	opts, err := redis.ParseURL(addr)
	if err != nil {
		return nil, fmt.Errorf("parse redis url %q: %w", addr, err)
	}
	applyFallbackRedisAuth(opts, cfg)
	return opts, nil
}

func applyFallbackRedisAuth(opts *redis.Options, cfg config.RedisConfig) {
	if cfg.Password != "" && opts.Password == "" {
		opts.Password = cfg.Password
	}
	if cfg.DB > 0 && opts.DB == 0 {
		opts.DB = cfg.DB
	}
}

// RedisService implements google.golang.org/adk/v2/session.Service backed by Redis with TTL.
type RedisService struct {
	client redis.UniversalClient
	prefix string
	ttl    time.Duration
	mu     sync.Mutex
}

type storedSession struct {
	ID             string           `json:"id"`
	AppName        string           `json:"appName"`
	UserID         string           `json:"userId"`
	State          map[string]any   `json:"state"`
	Events         []*session.Event `json:"events"`
	LastUpdateTime time.Time        `json:"lastUpdateTime"`
}

func NewRedisService(client redis.UniversalClient, prefix string, ttl time.Duration) *RedisService {
	if prefix == "" {
		prefix = "davis:adk:session:"
	}
	if ttl <= 0 {
		ttl = 24 * time.Hour
	}
	return &RedisService{client: client, prefix: prefix, ttl: ttl}
}

func (s *RedisService) sessionKey(appName, userID, sessionID string) string {
	return fmt.Sprintf("%sdata:%s:%s:%s", s.prefix, appName, userID, sessionID)
}

func (s *RedisService) userIndexKey(appName, userID string) string {
	return fmt.Sprintf("%sidx:%s:%s", s.prefix, appName, userID)
}

func (s *RedisService) Create(ctx context.Context, req *session.CreateRequest) (*session.CreateResponse, error) {
	if !hasValidAppAndUser(req) {
		return nil, fmt.Errorf("appName and userId are required")
	}
	s.mu.Lock()
	defer s.mu.Unlock()

	sid := strings.TrimSpace(req.SessionID)
	if sid == "" {
		sid = uuid.NewString()
	}

	exists, err := s.client.Exists(ctx, s.sessionKey(req.AppName, req.UserID, sid)).Result()
	if err != nil {
		return nil, fmt.Errorf("check session existence: %w", err)
	}
	if exists > 0 {
		return nil, fmt.Errorf("session %q already exists", sid)
	}

	doc := &storedSession{
		ID:             sid,
		AppName:        req.AppName,
		UserID:         req.UserID,
		State:          sanitizePersistedState(req.State),
		Events:         []*session.Event{},
		LastUpdateTime: time.Now().UTC(),
	}
	if err := s.saveDoc(ctx, doc); err != nil {
		return nil, err
	}
	return &session.CreateResponse{Session: newLiveSession(doc)}, nil
}

func (s *RedisService) Get(ctx context.Context, req *session.GetRequest) (*session.GetResponse, error) {
	if !hasValidGetIdentity(req) {
		return nil, session.ErrNotFound
	}
	doc, err := s.loadDoc(ctx, req.AppName, req.UserID, req.SessionID)
	if err != nil {
		return nil, err
	}
	doc.Events = filterSessionEvents(doc.Events, req)
	return &session.GetResponse{Session: newLiveSession(doc)}, nil
}

func (s *RedisService) List(ctx context.Context, req *session.ListRequest) (*session.ListResponse, error) {
	if req == nil || strings.TrimSpace(req.AppName) == "" {
		return &session.ListResponse{}, nil
	}
	indexKeys, err := s.resolveIndexKeys(ctx, req.AppName, req.UserID)
	if err != nil {
		return nil, err
	}
	docs, err := s.collectIndexedSessions(ctx, indexKeys)
	if err != nil {
		return nil, err
	}
	sortStoredSessions(docs)
	return &session.ListResponse{Sessions: toSummarySessions(docs)}, nil
}

func (s *RedisService) Delete(ctx context.Context, req *session.DeleteRequest) error {
	if req == nil || strings.TrimSpace(req.AppName) == "" || strings.TrimSpace(req.UserID) == "" || strings.TrimSpace(req.SessionID) == "" {
		return nil
	}
	s.mu.Lock()
	defer s.mu.Unlock()

	dataKey := s.sessionKey(req.AppName, req.UserID, req.SessionID)
	idxKey := s.userIndexKey(req.AppName, req.UserID)
	pipe := s.client.Pipeline()
	pipe.Del(ctx, dataKey)
	pipe.SRem(ctx, idxKey, dataKey)
	_, err := pipe.Exec(ctx)
	return err
}

func (s *RedisService) AppendEvent(ctx context.Context, sess session.Session, ev *session.Event) error {
	if sess == nil || ev == nil {
		return fmt.Errorf("session and event must not be nil")
	}
	if ev.Partial {
		return nil
	}
	s.mu.Lock()
	defer s.mu.Unlock()

	prepareEventForStorage(ev)
	doc, err := s.loadDoc(ctx, sess.AppName(), sess.UserID(), sess.ID())
	if err != nil {
		return err
	}
	applyStateDelta(doc, sess, ev.Actions.StateDelta)

	cloned, err := cloneSessionEvent(ev)
	if err != nil {
		return err
	}
	doc.Events = append(doc.Events, cloned)
	doc.LastUpdateTime = time.Now().UTC()
	syncLiveSession(sess, cloned, doc.LastUpdateTime)
	return s.saveDoc(ctx, doc)
}

func hasValidAppAndUser(req *session.CreateRequest) bool {
	return req != nil && strings.TrimSpace(req.AppName) != "" && strings.TrimSpace(req.UserID) != ""
}

func hasValidGetIdentity(req *session.GetRequest) bool {
	return req != nil &&
		strings.TrimSpace(req.AppName) != "" &&
		strings.TrimSpace(req.UserID) != "" &&
		strings.TrimSpace(req.SessionID) != ""
}

func filterSessionEvents(events []*session.Event, req *session.GetRequest) []*session.Event {
	if req.ExcludeEvents {
		return nil
	}
	filtered := filterEventsAfter(events, req.After)
	if req.NumRecentEvents > 0 && len(filtered) > req.NumRecentEvents {
		return filtered[len(filtered)-req.NumRecentEvents:]
	}
	return filtered
}

func filterEventsAfter(events []*session.Event, after time.Time) []*session.Event {
	if after.IsZero() {
		return events
	}
	out := make([]*session.Event, 0, len(events))
	for _, ev := range events {
		if ev != nil && !ev.Timestamp.Before(after) {
			out = append(out, ev)
		}
	}
	return out
}

func (s *RedisService) resolveIndexKeys(ctx context.Context, appName, userID string) ([]string, error) {
	if strings.TrimSpace(userID) != "" {
		return []string{s.userIndexKey(appName, userID)}, nil
	}
	keys, err := s.client.Keys(ctx, fmt.Sprintf("%sidx:%s:*", s.prefix, appName)).Result()
	if err != nil {
		return nil, fmt.Errorf("scan session indices: %w", err)
	}
	return keys, nil
}

func (s *RedisService) collectIndexedSessions(ctx context.Context, indexKeys []string) ([]*storedSession, error) {
	var docs []*storedSession
	for _, idxKey := range indexKeys {
		batch, err := s.readIndexedGroup(ctx, idxKey)
		if err != nil {
			return nil, err
		}
		docs = append(docs, batch...)
	}
	return docs, nil
}

func (s *RedisService) readIndexedGroup(ctx context.Context, idxKey string) ([]*storedSession, error) {
	members, err := s.client.SMembers(ctx, idxKey).Result()
	if err != nil {
		return nil, fmt.Errorf("read session index %q: %w", idxKey, err)
	}
	docs := make([]*storedSession, 0, len(members))
	for _, dataKey := range members {
		doc, err := s.readOptionalSession(ctx, idxKey, dataKey)
		if err != nil {
			return nil, err
		}
		if doc != nil {
			docs = append(docs, doc)
		}
	}
	return docs, nil
}

func (s *RedisService) readOptionalSession(ctx context.Context, idxKey, dataKey string) (*storedSession, error) {
	raw, err := s.client.Get(ctx, dataKey).Bytes()
	if errors.Is(err, redis.Nil) {
		_ = s.client.SRem(ctx, idxKey, dataKey)
		return nil, nil
	}
	if err != nil {
		return nil, fmt.Errorf("read session %q: %w", dataKey, err)
	}
	var doc storedSession
	if err := json.Unmarshal(raw, &doc); err != nil {
		return nil, nil
	}
	return &doc, nil
}

func sortStoredSessions(docs []*storedSession) {
	slices.SortFunc(docs, func(a, b *storedSession) int {
		if c := a.LastUpdateTime.Compare(b.LastUpdateTime); c != 0 {
			return c
		}
		if c := cmp.Compare(a.UserID, b.UserID); c != 0 {
			return c
		}
		return cmp.Compare(a.ID, b.ID)
	})
}

func toSummarySessions(docs []*storedSession) []session.Session {
	out := make([]session.Session, 0, len(docs))
	for _, doc := range docs {
		doc.Events = nil
		out = append(out, newLiveSession(doc))
	}
	return out
}

func prepareEventForStorage(ev *session.Event) {
	if strings.TrimSpace(ev.ID) == "" {
		ev.ID = uuid.NewString()
	}
	if ev.Timestamp.IsZero() {
		ev.Timestamp = time.Now().UTC()
	}
	for k := range ev.Actions.StateDelta {
		if strings.HasPrefix(k, session.KeyPrefixTemp) {
			delete(ev.Actions.StateDelta, k)
		}
	}
}

func applyStateDelta(doc *storedSession, sess session.Session, delta map[string]any) {
	if doc.State == nil {
		doc.State = make(map[string]any)
	}
	for k, v := range delta {
		doc.State[k] = v
		_ = sess.State().Set(k, v)
	}
}

func cloneSessionEvent(ev *session.Event) (*session.Event, error) {
	evBytes, err := json.Marshal(ev)
	if err != nil {
		return nil, fmt.Errorf("marshal session event: %w", err)
	}
	var cloned session.Event
	if err := json.Unmarshal(evBytes, &cloned); err != nil {
		return nil, fmt.Errorf("unmarshal cloned event: %w", err)
	}
	return &cloned, nil
}

func syncLiveSession(sess session.Session, cloned *session.Event, updatedAt time.Time) {
	if live, ok := sess.(*liveSession); ok {
		live.events = append(live.events, cloned)
		live.lastUpdateTime = updatedAt
	}
}

func (s *RedisService) loadDoc(ctx context.Context, appName, userID, sessionID string) (*storedSession, error) {
	raw, err := s.client.Get(ctx, s.sessionKey(appName, userID, sessionID)).Bytes()
	if errors.Is(err, redis.Nil) {
		return nil, session.ErrNotFound
	}
	if err != nil {
		return nil, fmt.Errorf("redis get session: %w", err)
	}
	var doc storedSession
	if err := json.Unmarshal(raw, &doc); err != nil {
		return nil, fmt.Errorf("decode session %q: %w", sessionID, err)
	}
	if doc.State == nil {
		doc.State = make(map[string]any)
	}
	return &doc, nil
}

func (s *RedisService) saveDoc(ctx context.Context, doc *storedSession) error {
	raw, err := json.Marshal(doc)
	if err != nil {
		return fmt.Errorf("encode session %q: %w", doc.ID, err)
	}
	dataKey := s.sessionKey(doc.AppName, doc.UserID, doc.ID)
	idxKey := s.userIndexKey(doc.AppName, doc.UserID)
	pipe := s.client.Pipeline()
	pipe.Set(ctx, dataKey, raw, s.ttl)
	pipe.SAdd(ctx, idxKey, dataKey)
	pipe.Expire(ctx, idxKey, s.ttl+time.Hour)
	if _, err := pipe.Exec(ctx); err != nil {
		return fmt.Errorf("redis save session %q: %w", doc.ID, err)
	}
	return nil
}

func sanitizePersistedState(in map[string]any) map[string]any {
	out := make(map[string]any, len(in))
	for k, v := range in {
		if !strings.HasPrefix(k, session.KeyPrefixTemp) {
			out[k] = v
		}
	}
	return out
}

type liveSession struct {
	id             string
	appName        string
	userID         string
	state          *mapState
	events         []*session.Event
	lastUpdateTime time.Time
}

func newLiveSession(doc *storedSession) *liveSession {
	clonedState := make(map[string]any, len(doc.State))
	maps.Copy(clonedState, doc.State)
	events := make([]*session.Event, len(doc.Events))
	copy(events, doc.Events)
	return &liveSession{
		id:             doc.ID,
		appName:        doc.AppName,
		userID:         doc.UserID,
		state:          &mapState{values: clonedState},
		events:         events,
		lastUpdateTime: doc.LastUpdateTime,
	}
}

func (l *liveSession) ID() string                { return l.id }
func (l *liveSession) AppName() string           { return l.appName }
func (l *liveSession) UserID() string            { return l.userID }
func (l *liveSession) State() session.State      { return l.state }
func (l *liveSession) Events() session.Events    { return eventSlice(l.events) }
func (l *liveSession) LastUpdateTime() time.Time { return l.lastUpdateTime }

type mapState struct {
	mu     sync.RWMutex
	values map[string]any
}

func (m *mapState) Get(key string) (any, error) {
	m.mu.RLock()
	defer m.mu.RUnlock()
	v, ok := m.values[key]
	if !ok {
		return nil, session.ErrStateKeyNotExist
	}
	return v, nil
}

func (m *mapState) Set(key string, val any) error {
	m.mu.Lock()
	defer m.mu.Unlock()
	if m.values == nil {
		m.values = make(map[string]any)
	}
	m.values[key] = val
	return nil
}

func (m *mapState) All() iter.Seq2[string, any] {
	return func(yield func(string, any) bool) {
		m.mu.RLock()
		snap := make(map[string]any, len(m.values))
		maps.Copy(snap, m.values)
		m.mu.RUnlock()
		for k, v := range snap {
			if !yield(k, v) {
				return
			}
		}
	}
}

type eventSlice []*session.Event

func (e eventSlice) All() iter.Seq[*session.Event] {
	return func(yield func(*session.Event) bool) {
		for _, item := range e {
			if !yield(item) {
				return
			}
		}
	}
}

func (e eventSlice) Len() int                { return len(e) }
func (e eventSlice) At(i int) *session.Event { return e[i] }
