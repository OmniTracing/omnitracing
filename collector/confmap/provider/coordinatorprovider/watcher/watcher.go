package watcher

import (
	"fmt"
	"go.opentelemetry.io/collector/confmap"
	"go.uber.org/zap"
	"reflect"
)

type watcher struct {
	subscriber map[string]*Subscribers
	conf       *confmap.Conf
	logger     *zap.Logger
}

type Subscribers struct {
	subscriberValue any
	handlers        []NewValueHandler
}

type NewValueHandler func(key string, newVal any, oldVal any)

var globalWatcher *watcher

func InitWatcher(logger *zap.Logger) {
	globalWatcher = &watcher{
		subscriber: make(map[string]*Subscribers),
		logger:     logger,
	}
}

func (w *watcher) watch(key string, val interface{}, f NewValueHandler) {
	if _, ok := w.subscriber[key]; !ok {
		subscribers := &Subscribers{
			handlers: make([]NewValueHandler, 0),
		}
		if val != nil {
			subscribers.subscriberValue = val
		} else {
			subscribers.subscriberValue = w.conf.Get(key)
		}
		w.subscriber[key] = subscribers
	}

	subscriber := w.subscriber[key]
	subscriber.handlers = append(subscriber.handlers, f)
}

func (w *watcher) notify(key string, value any) {
	if _, ok := w.subscriber[key]; ok {
		subscriber := w.subscriber[key]
		if !reflect.DeepEqual(subscriber.subscriberValue, value) {
			for _, handler := range subscriber.handlers {
				w.logger.Info(fmt.Sprintf("subscriber change key: %s, value: %v", key, value))
				handler(key, value, subscriber.subscriberValue)
				// 更新为最新值
				w.subscriber[key].subscriberValue = value
			}
		}
	}
}

func (w *watcher) clearSubscribers() {
	w.subscriber = make(map[string]*Subscribers)
}

func Notify(Key string, Value any) {
	globalWatcher.notify(Key, Value)
}

func Watch(key string, f NewValueHandler) {
	globalWatcher.watch(key, nil, f)
}

// WatchWithValue 自带val 用于检查val是否有变化
func WatchWithValue(key string, val interface{}, f NewValueHandler) {
	globalWatcher.watch(key, val, f)
}

func Change(newConf *confmap.Conf) {
	for _, key := range newConf.AllKeys() {
		Notify(key, newConf.Get(key))
	}
}

func InitConf(retrieved *confmap.Retrieved) {
	conf, err := retrieved.AsConf()
	if err != nil {
		fmt.Println("init watcher conf failed", zap.Error(err))
	}
	globalWatcher.conf = conf
}

// ClearSubscribers 服务如果reload，那么注册的相关配置监听func对象应该清空，否则会一直保留
func ClearSubscribers() {
	globalWatcher.clearSubscribers()
}
