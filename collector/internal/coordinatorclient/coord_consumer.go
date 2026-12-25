package conn

import (
	"fmt"
	"strings"

	"go.uber.org/zap"
)

// 服务发现只走 K8s Service DNS（ADR-0002）。原 Polaris(L5) 寻址已移除，
// addr 形如 coordinator-headless:50051 或完整 URL。
const (
	Production    = "Production"
	NamingService = "polaris" // 保留常量仅为识别并拒绝旧格式前缀
)

type CoordConsumer interface {
	GetInstanceIp() (string, error)
	Close()
}

func NewCoordConsumer(logger *zap.Logger, addr string) (CoordConsumer, error) {
	if strings.HasPrefix(addr, NamingService+":") {
		// 旧配置（polaris:<modid:cmdid>）不再支持，明确报错而非静默走错地址
		return nil, fmt.Errorf("polaris 寻址已移除，请改用 K8s Service DNS，例如 coordinator-headless:50051（当前 addr=%q）", addr)
	}
	return NewHostConsumer(logger, addr), nil
}
