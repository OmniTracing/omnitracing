package process

import (
	"context"
	"encoding/binary"
	"fmt"
	"os"
	"runtime"
	"strings"
	"sync"

	"github.com/go-kratos/kratos/v2/log"
	pb "github.com/omnitracing/omnitracing/server/coordinator/api/coord"
	"github.com/omnitracing/omnitracing/server/coordinator/internal/cache"
	"github.com/omnitracing/omnitracing/server/coordinator/internal/conf"
	"github.com/omnitracing/omnitracing/server/coordinator/internal/model"
	"github.com/omnitracing/omnitracing/server/coordinator/internal/utils"
	"github.com/redis/go-redis/v9"
)

const (
	DefaultTraceChannel string = "coordinator:sampled-trace-ids"
	traceChannelEnvKey  string = "COORDINATOR_PUBSUB_CHANNEL"
)

type TraceIdSynchro struct {
	synchro      Synchro
	traceIdCache *cache.TraceIdCache
}

func NewTraceIdSynchro(synchro Synchro, traceIdCache *cache.TraceIdCache) (*TraceIdSynchro, func(), error) {
	traceIdSynchro := &TraceIdSynchro{
		synchro:      synchro,
		traceIdCache: traceIdCache,
	}
	traceIdSynchro.Start()
	cleanup := func() {
		log.Warn("closing trace id synchro")
		synchro.Close()
	}
	return traceIdSynchro, cleanup, nil
}

func (t *TraceIdSynchro) Sync(req *pb.ReportTraceIdRequest) {
	t.synchro.Sync(req)
}

func (t *TraceIdSynchro) Start() {
	go func() {
		for req := range t.synchro.Receiver() {
			t.traceIdCache.StoreBatch(model.TransformBytesToTraceId(req.GetTraceIds()))
			log.Debug("handler receiver reportTidReq")
		}
	}()
}

type Synchro interface {
	Sync(*pb.ReportTraceIdRequest)
	Receiver() chan *pb.ReportTraceIdRequest
	Close()
}

type RedisPubSubSynchro struct {
	client             redis.UniversalClient
	pubsub             *redis.PubSub
	channel            string
	podName            string
	ctx                context.Context
	cancel             context.CancelFunc
	closeOnce          sync.Once
	pendingSyncTraceId chan *pb.ReportTraceIdRequest
	syncTraceIdChan    chan *pb.ReportTraceIdRequest
}

func newPubSubRedisClient(c *conf.Data_Redis) redis.UniversalClient {
	if c.GetRedisType() == "cluster" {
		return redis.NewClusterClient(&redis.ClusterOptions{
			Addrs:    strings.Split(c.GetAddr(), ","),
			Password: c.GetPassword(),
		})
	}
	return redis.NewClient(&redis.Options{
		Addr:     c.GetAddr(),
		Password: c.GetPassword(),
		DB:       0,
	})
}

func resolveTraceChannel() string {
	if ch := strings.TrimSpace(os.Getenv(traceChannelEnvKey)); ch != "" {
		return ch
	}
	return DefaultTraceChannel
}

func NewRedisPubSubSynchro(bc *conf.Application) (Synchro, error) {
	client := newPubSubRedisClient(bc.GetData().GetRedis())
	channel := resolveTraceChannel()
	ctx, cancel := context.WithCancel(context.Background())
	pubsub := client.Subscribe(ctx, channel)
	if _, err := pubsub.Receive(ctx); err != nil {
		log.Warnf("redis pubsub initial subscribe warning on %s: %v", channel, err)
	}

	instanceName := utils.GetInstanceName()
	log.Infof("Using Redis Pub/Sub trace sync: instance=%s channel=%s", instanceName, channel)

	synchro := &RedisPubSubSynchro{
		client:             client,
		pubsub:             pubsub,
		channel:            channel,
		podName:            instanceName,
		ctx:                ctx,
		cancel:             cancel,
		syncTraceIdChan:    make(chan *pb.ReportTraceIdRequest, 2*runtime.NumCPU()),
		pendingSyncTraceId: make(chan *pb.ReportTraceIdRequest, 2*runtime.NumCPU()),
	}
	go synchro.publishLoop()
	go synchro.receiveLoop()
	return synchro, nil
}

func (r *RedisPubSubSynchro) Sync(req *pb.ReportTraceIdRequest) {
	select {
	case <-r.ctx.Done():
	case r.syncTraceIdChan <- req:
	}
}

func (r *RedisPubSubSynchro) Receiver() chan *pb.ReportTraceIdRequest {
	return r.pendingSyncTraceId
}

func (r *RedisPubSubSynchro) Close() {
	r.closeOnce.Do(func() {
		r.cancel()
		if r.pubsub != nil {
			_ = r.pubsub.Close()
		}
		if r.client != nil {
			_ = r.client.Close()
		}
		close(r.syncTraceIdChan)
		close(r.pendingSyncTraceId)
	})
}

func (r *RedisPubSubSynchro) publishLoop() {
	for req := range r.syncTraceIdChan {
		frame, err := EncodeFrame(r.podName, req.GetTraceIds())
		if err != nil {
			log.Errorf("encode traceId frame failed: %v", err)
			continue
		}
		if err := r.client.Publish(r.ctx, r.channel, frame).Err(); err != nil && r.ctx.Err() == nil {
			log.Errorf("redis publish traceId frame failed: %v", err)
		}
	}
}

func (r *RedisPubSubSynchro) receiveLoop() {
	ch := r.pubsub.Channel()
	for {
		select {
		case <-r.ctx.Done():
			return
		case msg, ok := <-ch:
			if !ok {
				return
			}
			r.handlePayload([]byte(msg.Payload))
		}
	}
}

func (r *RedisPubSubSynchro) handlePayload(raw []byte) {
	sender, ids, err := DecodeFrame(raw)
	if err != nil {
		log.Errorf("decode traceId frame failed: %v", err)
		return
	}
	if sender == r.podName {
		return
	}
	select {
	case <-r.ctx.Done():
	case r.pendingSyncTraceId <- &pb.ReportTraceIdRequest{TraceIds: ids}:
	}
}

// EncodeFrame packs [2-byte big-endian len(podName)][podName][16*N traceId bytes].
func EncodeFrame(podName string, traceIds [][]byte) ([]byte, error) {
	if len(podName) > 65535 {
		return nil, fmt.Errorf("podName exceeds uint16 length limit")
	}
	traceBytes, err := Serialize(traceIds)
	if err != nil {
		return nil, err
	}
	frame := make([]byte, 2+len(podName)+len(traceBytes))
	binary.BigEndian.PutUint16(frame[:2], uint16(len(podName)))
	copy(frame[2:2+len(podName)], podName)
	copy(frame[2+len(podName):], traceBytes)
	return frame, nil
}

// DecodeFrame unpacks a frame encoded by EncodeFrame.
func DecodeFrame(data []byte) (string, [][]byte, error) {
	if len(data) < 2 {
		return "", nil, fmt.Errorf("frame too short")
	}
	nameLen := int(binary.BigEndian.Uint16(data[:2]))
	if len(data) < 2+nameLen {
		return "", nil, fmt.Errorf("truncated podName in frame")
	}
	podName := string(data[2 : 2+nameLen])
	ids, err := Deserialize(data[2+nameLen:])
	if err != nil {
		return "", nil, err
	}
	return podName, ids, nil
}

func Serialize(slices [][]byte) ([]byte, error) {
	buf := make([]byte, 0, len(slices)*16)
	for _, s := range slices {
		if len(s) != 16 {
			return nil, fmt.Errorf("all byte len must be 16")
		}
		buf = append(buf, s...)
	}
	return buf, nil
}

func Deserialize(data []byte) ([][]byte, error) {
	if len(data)%16 != 0 {
		return nil, fmt.Errorf("the data length must be a multiple of 16")
	}
	slices := make([][]byte, 0, len(data)/16)
	for i := 0; i < len(data); i += 16 {
		slice := make([]byte, 16)
		copy(slice, data[i:i+16])
		slices = append(slices, slice)
	}
	return slices, nil
}
