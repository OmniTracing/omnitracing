package coordinatorprovider

import (
	"context"
	"fmt"
	"github.com/omnitracing/omnitracing/collector/confmap/provider/coordinatorprovider/watcher"
	coordinatorclient "github.com/omnitracing/omnitracing/collector/internal/coordinatorclient"
	
	"go.opentelemetry.io/collector/confmap"
	"go.uber.org/zap"
	"path/filepath"
	"strings"
	"time"
)

type provider struct {
	client *coordinatorclient.CoordinatorClient
	// 服务名，sidecar模式只会有一个，物理机混部模式可能有多个，支持不同服务产生的span有不同的采样策略，当有多个时不从远端拉取静态配置
	// 如果数量为0，也不从远端拉取配置，因为不知道拉哪个服务的配置
	services []string

	serviceConfigVersion []*coordinatorclient.ServiceConfigVersion

	// 服务数量大于1时，不动态更新静态配置，只读取默认文件配置
	updateStaticsConfig bool

	logger *zap.Logger

	// 如果静态变量立即更新，用于重启服务
	collectorWatcher confmap.WatcherFunc

	stopChan chan struct{}

	coordUri string
}

const (
	SchemeName = "coord"
)

func NewFactory() confmap.ProviderFactory {
	return confmap.NewProviderFactory(newProvider)
}

func newProvider(setting confmap.ProviderSettings) confmap.Provider {
	watcher.InitWatcher(setting.Logger)
	InitRuntimeInfo()

	services := GetServices()
	return &provider{
		logger:              setting.Logger,
		services:            services,
		updateStaticsConfig: len(services) <= 1,
		stopChan:            make(chan struct{}),
	}
}

// Retrieve 初始化时调用, 只会调用一次
func (p *provider) Retrieve(_ context.Context, uri string, watcherFunc confmap.WatcherFunc) (*confmap.Retrieved, error) {
	if !strings.HasPrefix(uri, SchemeName+":") {
		p.logger.Error(fmt.Sprintf("%q uri is not supported by %q provider", uri, SchemeName))
		retrieved, _ := confmap.NewRetrievedFromYAML(make([]byte, 0))
		return retrieved, nil
	}

	p.coordUri = filepath.Clean(uri[len(SchemeName)+1:])

	p.collectorWatcher = watcherFunc

	serviceConfigVersion := make([]*coordinatorclient.ServiceConfigVersion, 0)
	for _, service := range p.services {
		serviceConfigVersion = append(serviceConfigVersion, &coordinatorclient.ServiceConfigVersion{
			ServiceName:          service,
			DynamicConfigVersion: -1,
			StaticConfigVersion:  -1,
			Namespace:            GetNamespace(),
		})
	}
	p.serviceConfigVersion = serviceConfigVersion

	go func() {
		p.listenForChange()
	}()

	retrieved := p.readRetrieved()

	watcher.InitConf(retrieved)

	return retrieved, nil
}

func (p *provider) Scheme() string {
	return SchemeName
}

// readRetrieved 获取配置，如果配置获取失败，返回空配置，不返回err 避免启动失败
func (p *provider) readRetrieved() *confmap.Retrieved {
	emptyRetrieved, _ := confmap.NewRetrievedFromYAML(make([]byte, 0))
	var err error
	if p.client == nil {
		// 尝试获取客户端
		p.client, err = coordinatorclient.NewCoordinatorClient(p.logger, p.coordUri)
		if err != nil {
			p.logger.Error("Failed to create coordinator client", zap.Error(err))
			return emptyRetrieved
		}
	}

	// 请求coord服务，获取最新变量。
	content, immediatelyUpdate, err := p.client.GetLastConfig(p.serviceConfigVersion, p.updateStaticsConfig)
	if err != nil {
		p.logger.Error("unable to get last config", zap.Error(err))
		return emptyRetrieved
	}
	if len(content) > 0 {
		p.logger.Info(fmt.Sprintf("get last config services : %s, serviceConfigVersion:%+v, namespace: %s, config:\n %s", p.services, p.serviceConfigVersion, GetNamespace(), content))
	}

	// 直接重启服务了，所有配置重启后直接拉取最新的
	if immediatelyUpdate {
		p.logger.Info("static config immediately update, reload service")
		p.collectorWatcher(&confmap.ChangeEvent{Error: nil})
		watcher.ClearSubscribers()
		return emptyRetrieved
	}

	retrieved, err := confmap.NewRetrievedFromYAML(content)
	if err != nil {
		p.logger.Error("unable to parse the file", zap.Error(err))
		return emptyRetrieved
	}

	return retrieved
}

func (p *provider) Shutdown(ctx context.Context) error {
	if p.client != nil {
		p.client.Close()
	}
	p.stopChan <- struct{}{}
	return nil
}

func (p *provider) listenForChange() {
	p.logger.Info("begin listen for config change")
	timeTicker := time.NewTicker(10 * time.Second)
	defer timeTicker.Stop()
	for {
		select {
		case <-timeTicker.C:
			retrieved := p.readRetrieved()
			if retrieved != nil {
				conf, _ := retrieved.AsConf()
				watcher.Change(conf)
			}
		case <-p.stopChan:
			return
		}
	}
}
