package conn

import (
	"fmt"
	coord "github.com/omnitracing/omnitracing/collector/internal/coordinatorclient/proto"
	"go.uber.org/zap"
	"google.golang.org/grpc"
	"google.golang.org/grpc/credentials/insecure"
	"math/rand"
	"time"
)

type Pool interface {
	Get() *grpc.ClientConn
	GetSamplerClient() coord.TraceSamplerClient
	GetConfigClient() coord.AgentCollectorConfigClient
	Close()
	TryNewConn()
}

const (
	RandomSwitchIntervalUnit = time.Minute
	MinRandomSwitchInterval  = 5
	MaxRandomSwitchInterval  = 10
)

type RandomLoadBalancePool struct {
	conn                  *grpc.ClientConn
	addr                  string
	stopChan              chan struct{}
	logger                *zap.Logger
	timerTick             *time.Ticker
	traceSamplerClient    coord.TraceSamplerClient
	collectorConfigClient coord.AgentCollectorConfigClient
	coordConsumer         CoordConsumer
}

var (
	singlePool Pool
)

func GetConnPool(logger *zap.Logger, addr string) (Pool, error) {
	var err error

	if singlePool == nil {
		singlePool, err = NewRandomLoadBalancePool(logger, addr)
	}

	return singlePool, err
}

func NewRandomLoadBalancePool(logger *zap.Logger, addr string) (Pool, error) {
	coordConsumer, err := NewCoordConsumer(logger, addr)
	if err != nil {
		return nil, err
	}
	pool := &RandomLoadBalancePool{
		addr:          addr,
		logger:        logger,
		stopChan:      make(chan struct{}),
		coordConsumer: coordConsumer,
	}

	conn, err := pool.getConn()
	if err != nil {
		return nil, err
	}
	conn.Connect()

	pool.conn = conn
	pool.traceSamplerClient = coord.NewTraceSamplerClient(conn)
	pool.collectorConfigClient = coord.NewAgentCollectorConfigClient(conn)

	go pool.randomSwitch()

	return pool, nil
}

func (p *RandomLoadBalancePool) Get() *grpc.ClientConn {
	return p.conn
}

func (p *RandomLoadBalancePool) Close() {
	err := p.conn.Close()
	p.timerTick.Stop()
	close(p.stopChan)
	if err != nil {
		p.logger.Error("failed to close connection", zap.Error(err))
		return
	}
	p.coordConsumer.Close()
}

func (p *RandomLoadBalancePool) GetSamplerClient() coord.TraceSamplerClient {
	return p.traceSamplerClient
}

func (p *RandomLoadBalancePool) GetConfigClient() coord.AgentCollectorConfigClient {
	return p.collectorConfigClient
}

func (p *RandomLoadBalancePool) randomSwitch() {
	r := rand.New(rand.NewSource(time.Now().UnixNano()))
	randTime := 0
	p.timerTick = time.NewTicker(RandomSwitchIntervalUnit)
	for {
		select {
		case <-p.timerTick.C:
			p.switchConn()
		case <-p.stopChan:
			p.logger.Info("RandomLoadBalancePool stopped")
			return
		}
		randTime = r.Intn(MaxRandomSwitchInterval-MinRandomSwitchInterval+1) + MinRandomSwitchInterval
		p.timerTick.Reset(time.Duration(randTime) * RandomSwitchIntervalUnit)
	}
}

func (p *RandomLoadBalancePool) switchConn() {
	newConn, err := p.getConn()
	if err != nil {
		p.logger.Error("failed to create to new conn", zap.Error(err))
		return
	}
	newConn.Connect()

	retireConn := p.conn
	p.conn = newConn
	p.traceSamplerClient = coord.NewTraceSamplerClient(newConn)
	p.collectorConfigClient = coord.NewAgentCollectorConfigClient(newConn)
	err = retireConn.Close()
	if err != nil {
		p.logger.Error("failed to close retire conn", zap.Error(err))
	}
}

// TryNewConn 服务不可以时，重新获取链接
func (p *RandomLoadBalancePool) TryNewConn() {
	p.switchConn()
	r := rand.New(rand.NewSource(time.Now().UnixNano()))
	randTime := r.Intn(MaxRandomSwitchInterval-MinRandomSwitchInterval+1) + MinRandomSwitchInterval
	p.timerTick.Reset(time.Duration(randTime) * RandomSwitchIntervalUnit)
}

// 考虑到获取连接可能失败，这里也只获取coordinator连接, 不应该阻碍整体运行，在后续间隔一段时间后会尝试重新获取连接
func (p *RandomLoadBalancePool) getConn() (*grpc.ClientConn, error) {
	addr, err := p.coordConsumer.GetInstanceIp()
	if err != nil {
		p.logger.Error("failed to get instance ip", zap.Error(err))
	}

	p.logger.Debug(fmt.Sprintf("get coordinator instance addr: %s", addr))

	newConn, err := grpc.NewClient(addr, grpc.WithTransportCredentials(insecure.NewCredentials()))
	if err != nil {
		return nil, err
	}
	return newConn, nil
}
