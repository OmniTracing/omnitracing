package sessionstore_test

import (
	"context"
	"errors"
	"testing"
	"time"

	"github.com/alicebob/miniredis/v2"
	"github.com/omnitracing/omnitracing/ai/davis-agent/internal/config"
	"github.com/omnitracing/omnitracing/ai/davis-agent/internal/sessionstore"
	"google.golang.org/adk/v2/model"
	"google.golang.org/adk/v2/session"
	"google.golang.org/genai"
)

func TestRedisServiceLifecycleAndEventPersistence(t *testing.T) {
	mr := miniredis.RunT(t)
	ctx := context.Background()

	svc, closeFn, err := sessionstore.NewService(ctx, config.RedisConfig{
		Address:         "redis://" + mr.Addr(),
		SessionTTLHours: 1,
		KeyPrefix:       "test:davis:session:",
	})
	if err != nil {
		t.Fatalf("NewService failed: %v", err)
	}
	defer func() { _ = closeFn() }()

	created, err := svc.Create(ctx, &session.CreateRequest{
		AppName:   "davis",
		UserID:    "alice",
		SessionID: "conv-1",
		State: map[string]any{
			"service":      "checkout",
			"temp:scratch": "ephemeral",
		},
	})
	if err != nil {
		t.Fatalf("Create failed: %v", err)
	}
	if _, err := created.Session.State().Get("temp:scratch"); !errors.Is(err, session.ErrStateKeyNotExist) {
		t.Fatalf("expected temp: state key to be stripped, got err=%v", err)
	}

	ev := &session.Event{
		Author: "davis",
		LLMResponse: model.LLMResponse{
			Content: genai.NewContentFromText("Root cause: DB pool exhausted", genai.RoleModel),
		},
		Actions: session.EventActions{
			StateDelta: map[string]any{
				"last_incident": "INC-1001",
				"temp:step":     1,
			},
		},
	}
	if err := svc.AppendEvent(ctx, created.Session, ev); err != nil {
		t.Fatalf("AppendEvent failed: %v", err)
	}
	if ev.ID == "" {
		t.Fatalf("AppendEvent must assign event.ID in place")
	}

	got, err := svc.Get(ctx, &session.GetRequest{
		AppName:   "davis",
		UserID:    "alice",
		SessionID: "conv-1",
	})
	if err != nil {
		t.Fatalf("Get failed: %v", err)
	}
	if got.Session.Events().Len() != 1 {
		t.Fatalf("expected 1 persisted event, got %d", got.Session.Events().Len())
	}
	inc, err := got.Session.State().Get("last_incident")
	if err != nil || inc != "INC-1001" {
		t.Fatalf("expected persisted state last_incident=INC-1001, got %v (err=%v)", inc, err)
	}

	listed, err := svc.List(ctx, &session.ListRequest{AppName: "davis", UserID: "alice"})
	if err != nil || len(listed.Sessions) != 1 {
		t.Fatalf("List expected 1 session, got %d (err=%v)", len(listed.Sessions), err)
	}

	mr.FastForward(2 * time.Hour)
	if _, err := svc.Get(ctx, &session.GetRequest{AppName: "davis", UserID: "alice", SessionID: "conv-1"}); !errors.Is(err, session.ErrNotFound) {
		t.Fatalf("expected ErrNotFound after TTL expiry, got %v", err)
	}
}
