package kafka

import (
	"context"
	"errors"
	"github.com/toolkits/pkg/logger"
	"sync"
	"time"

	"github.com/IBM/sarama"
)

// 并针对常见的消息队列使用场景，尽可能地覆盖 Kafka 细节复杂度，提供更加简单易用的使用方式，提高开发效率。
//
//	m, err := messenger.NewMessenger(addrs, nil)
//
//	// 异步发送消息
//	m.Send("topic", []byte("message-1"), []byte("message-2"))
//
//	// 同步发送消息
//	err = m.SendSync("topic", []byte("message-1"), []byte("message-2"))
//
//	// 发送消息，附带超时时间
//	err = m.NewSender().WithTTL(time.Hour).Send("topic", []byte("message-1"))
//
//	// 消费主题下的消息
//	err = m.Consume(ctx, []string{ "topic" }, func (msg *sarama.ConsumerMessage) error {
//		value := string(msg.Value)
//		log.Println(value)
//		return nil
//	})
//
// 提供了死信队列、消息重试等原生 Kafka 不支持的功能，并保证消息的 “最少一次消费”。
type Messenger struct {
	brokerAddrs []string
	config      *sarama.Config
	lock        sync.Mutex

	isClosed bool

	Client         sarama.Client
	Producer       sarama.AsyncProducer
	SyncProducer   sarama.SyncProducer
	ConsumerGroups []sarama.ConsumerGroup

	consumeErrorHandler        func(err error)
	produceAsyncErrorHandler   func(err *sarama.ProducerError)
	produceAsyncSuccessHandler func(msg *sarama.ProducerMessage)
	warning                    func(warning string)
}

// NewMessenger 初始化一个 Messenger 实例。
//
// Messenger 是基于 Kafka 的消息队列封装，提供了死信队列、消息重试等原生 Kafka 不支持的功能，并保证消息的 “最少一次消费”。
//
//	m, err := messenger.NewMessenger([]string{ "localhost:9020" }, nil)
//	if err != nil {
//		log.Fatal(err)
//	}
//	defer m.Close()
//
// 注意：当实例不再使用时，请务必 Close，否则可能导致内存溢出。
func NewMessenger(brokerAddrs []string, config *sarama.Config) (*Messenger, error) {
	if config == nil {
		config = sarama.NewConfig()
	}
	config.Version = sarama.V1_1_1_0
	config.Producer.Return.Errors = true
	config.Producer.Return.Successes = true
	config.Producer.RequiredAcks = sarama.WaitForLocal
	config.Consumer.Return.Errors = true
	config.Consumer.Offsets.AutoCommit.Enable = false

	client, err := sarama.NewClient(brokerAddrs, config)
	if err != nil {
		return nil, err
	}
	producer, err := sarama.NewAsyncProducer(brokerAddrs, config)
	if err != nil {
		return nil, err
	}
	syncProducer, err := sarama.NewSyncProducer(brokerAddrs, config)
	if err != nil {
		logger.Errorf("kafka NewSyncProducer error, err=%v", err)
		err := producer.Close()
		if err != nil {
			logger.Errorf("kafka NewSyncProducer close error, err=%v", err)
			return nil, err
		}
		return nil, err
	}

	m := &Messenger{
		brokerAddrs:                brokerAddrs,
		config:                     config,
		Client:                     client,
		Producer:                   producer,
		SyncProducer:               syncProducer,
		ConsumerGroups:             []sarama.ConsumerGroup{},
		consumeErrorHandler:        DefaultHandlers.ConsumeErrorHandler,
		produceAsyncErrorHandler:   DefaultHandlers.ProduceAsyncErrorHandler,
		produceAsyncSuccessHandler: DefaultHandlers.ProduceAsyncSuccessHandler,
		warning:                    DefaultHandlers.Warning,
	}

	go func() {
		for err := range m.Producer.Errors() {
			// 在新的协程中处理，防止开发者自定义 handler 出现 panic，导致外部 Errors 消费协程退出、Errors 堵塞、以及最终导致的发送中断
			go m.produceAsyncErrorHandler(err)
		}
	}()
	go func() {
		for msg := range m.Producer.Successes() {
			// 在新的协程中处理，防止开发者自定义 handler 出现 panic，导致外部 Successes 消费协程退出、Successes 堵塞、以及最终导致的发送中断
			go m.produceAsyncSuccessHandler(msg)
		}
	}()

	return m, nil
}

// Close 将关闭当前实例，清空内部的缓存(包括排队中的未消费消息、等待中的异步发送消息)，并关闭与 kafka brokers 通信的底层连接。
//
// 注意：当实例不再需要时，请务必调用 Close，否则将可能导致内存溢出。
func (m *Messenger) Close() error {
	logger.Info("close kafka start")
	m.lock.Lock()
	defer m.lock.Unlock()

	if m.isClosed {
		return nil
	}

	for ix, cg := range m.ConsumerGroups {
		err := cg.Close()
		if err != nil {
			logger.Error("kafka ConsumerGroups close error, err=%v", err)
			m.ConsumerGroups = m.ConsumerGroups[ix:]
			return err
		}
	}
	m.ConsumerGroups = []sarama.ConsumerGroup{}

	err := m.Producer.Close()
	if err != nil {
		logger.Errorf("kafka Producer close error, err=%v", err)
		//return err
	}

	err = m.SyncProducer.Close()
	if err!= nil {
		logger.Errorf("kafka SyncProducer close error, err=%v", err)
	}

	err = m.Client.Close()
	if err!= nil {
		logger.Errorf("kafka Client close error, err=%v", err)
	}

	m.isClosed = true
	logger.Infof("close kafka end, err=%v", err)
	return err
}

// ConsumeConf 消费配置
type ConsumeConf struct {
	GroupID          string
	Topics           []string                                // 消费的主题
	Handler          func(msg *sarama.ConsumerMessage) error // 消息处理函数
	DeadLetterSuffix string                                  // 死信主题后缀
	MaxRetries       int                                     // 最大重试次数
	RetriesInterval  time.Duration                           // 重试时间间隔
}

// Consume 监听、等待、消费主题下的消息。
//
//	err := m.Consume(ctx, []string{ "topic" }, func (msg *sarama.ConsumerMessage) error {
//		value := string(msg.Value)
//		log.Println(value)
//		return nil
//	})
//
// 正常情况下，这个函数执行后将堵塞当前协程，并不断地监听、等待和消费主题下的消息。
// 对于一些致命错误，这个函数将不再堵塞协程，而是直接返回错误，比如 topics 不存在、broker 无法访问。
//
// 当消息消费过程中出现错误，将等待 1 秒自动重试。这个重试过程最多会重复 3 次。
// 当消息重新消费超过 3 次时，这个消息将自动写入死信队列。死信队列的主题名为原主题名+ "-dl"。
// 你可以使用 HandleConsumeError 来监听消息消费失败的错误，以及消费过程中的其他异常。
//
// 注意：因为同一消息可能被重复多次消费，所以 Handler 在实现时必须保证幂等。
func (m *Messenger) Consume(ctx context.Context,
	topics []string, handler func(msg *sarama.ConsumerMessage) error) error {
	return m.ConsumeWithSpecialGroup(ctx, "default", topics, handler)
}

// ConsumeWithSpecialGroup 以特定的 group 监听、等待、消费主题下的消息。
//
//	err := m.ConsumeWithSpecialGroup("groupID", []string{ "topic" }, func (msg *sarama.ConsumerMessage) error {
//		value := string(msg.Value)
//		log.Println(value)
//		return nil
//	})
//
// 正常情况下，这个函数执行后将堵塞当前协程，并不断地监听、等待和消费主题下的消息。
// 对于一些致命错误，这个函数将不再堵塞协程，而是直接返回错误，比如 topics 不存在、broker 无法访问。
//
// 当消息消费过程中出现错误，将等待 1 秒自动重试。这个重试过程最多会重复 3 次。
// 当消息重新消费超过 3 次时，这个消息将自动写入死信队列。死信队列的主题名为原主题名+ "-dl"。
// 你可以使用 HandleConsumeError 来监听消息消费失败的错误，以及消费过程中的其他异常。
//
// 注意：因为同一消息可能被重复多次消费，所以 Handler 在实现时必须保证幂等。
func (m *Messenger) ConsumeWithSpecialGroup(
	ctx context.Context,
	groupID string,
	topics []string, handler func(msg *sarama.ConsumerMessage) error,
) error {
	conf := ConsumeConf{
		GroupID:          groupID,
		Topics:           topics,
		Handler:          handler,
		DeadLetterSuffix: "-dl",
		MaxRetries:       3,
		RetriesInterval:  time.Second * 1,
	}
	return m.ConsumeWithConf(ctx, conf)
}

// ConsumeWithConf 监听、等待、消费主题下的消息。这个函数提供了更详细的配置来修改消费行为。
//
// 正常情况下，这个函数执行后将堵塞当前协程，并不断地监听、等待和消费主题下的消息。
// 对于一些致命错误，这个函数将不再堵塞协程，而是直接返回错误，比如 topics 不存在、broker 无法访问。
//
// 当消息消费过程中出现错误，将等待一定时间（根据配置 RetriesInterval）后自动重试。
// 当消息重新消费超过最大重试次数（根据配置 MaxRetries）时，这个消息将自动写入死信队列。死信队列的主题名为原主题名+私信后缀（配置 DeadLetterSuffix）。
// 你可以使用 HandleConsumeError 来监听消息消费失败的错误，以及消费过程中的其他异常。
//
// 注意：最大重试次数仅作用于本地，并不能决定在整个分布式系统中同一条消息的最大消费次数。
//
// 注意：因为同一消息可能被重复多次消费，所以 Handler 在实现时必须保证幂等。
func (m *Messenger) ConsumeWithConf(ctx context.Context, conf ConsumeConf) error {
	if conf.GroupID == "" {
		return errors.New("GroupId cannot be empty string")
	}
	if conf.DeadLetterSuffix == "" {
		return errors.New("DeadLetterSuffix cannot be empty string")
	}

	cg, err := m.addConsumeGroup(conf.GroupID)
	if err != nil {
		return err
	}
	handler := consumeHandler{
		messenger:        m,
		handle:           conf.Handler,
		deadletterSuffix: conf.DeadLetterSuffix,
		maxRetries:       conf.MaxRetries,
		warning:          m.warning,
	}
	return cg.Consume(ctx, conf.Topics, handler)
}

func (m *Messenger) addConsumeGroup(groupID string) (sarama.ConsumerGroup, error) {
	// 同个 consumer group 不能多次重复 consume，因此每次都初始化新的实例
	cg, err := sarama.NewConsumerGroup(m.brokerAddrs, groupID, m.config)
	if err != nil {
		return nil, err
	}

	m.lock.Lock()
	m.ConsumerGroups = append(m.ConsumerGroups, cg)
	m.lock.Unlock()

	go func() {
		for err := range cg.Errors() {
			// 在新的协程中处理，防止开发者自定义 handler 出现 panic，导致外部 Errors 消费协程退出、Errors 堵塞、以及最终导致的消费中断
			go m.consumeErrorHandler(err)
		}
	}()

	return cg, nil
}

// NewSender 返回一个 SendBuilder 实例，这个实例提供了更多发送相关的配置项和功能。
//
//				// 发送消息，附带消息超时时间
//	 		err := m.NewSender().WithTTL(time.Hour).Send("topic", []byte("message-value"))
func (m *Messenger) NewSender() *SendBuilder {
	return newSendBuilder(m)
}

// Send 以异步的方式批量发送消息。这个函数提供了良好性能，是消息发送的推荐方法。
//
//	m.Send("topic", []byte("message-1"), []byte("message-2"))
//
// 你还可以利用 HandleProduceAsyncSuccess 和 HandleProduceAsyncError 来监听异步发送的成功和错误。
//
// 注意： 因为发送过程是异步的，当这个函数返回时，并不代表消息已经发送成功（可能正在排队发送）。如果你希望同步发送，可以使用 SendSync。
func (m *Messenger) Send(topic string, values ...[]byte) {
	m.NewSender().Send(topic, values...)
}

// SendSync 以同步的方式发送消息。
//
//	err := m.SendSync("topic", []byte("message-1"), []byte("message-2"))
//
// 理想情况下，只有当 kafka broker 接受到消息后，这个函数才会返回。
// 如果同时发送多条消息，当其中存在消息发送失败的情况，将返回 error。
func (m *Messenger) SendSync(topic string, values ...[]byte) error {
	return m.NewSender().SendSync(topic, values...)
}

// SendRaw 以异步的方式批量发送消息。这个函数提供了良好性能，是消息发送的推荐方法。
//
//	m.SendRaw(&sarama.ProducerMessage{
//		Topic: "topic",
//		Value: sarama.ByteEncoder(buf),
//	})
//
// 你还可以利用 HandleProduceAsyncSuccess 和 HandleProduceAsyncError 来监听异步发送的成功和错误。
//
// 注意： 因为发送过程是异步的，当这个函数返回时，并不代表消息已经发送成功（可能正在排队发送）。如果你希望同步发送，可以使用 SendRawSync。
func (m *Messenger) SendRaw(msgs ...*sarama.ProducerMessage) {
	m.NewSender().SendRaw(msgs...)
}

// SendRawSync 以同步的方式发送消息。
//
//	err := m.SendRawSync(&sarama.ProducerMessage{
//		Topic: "topic",
//		Value: sarama.ByteEncoder(buf),
//	})
//
// 理想情况下，只有当 kafka broker 接受到消息后，这个函数才会返回。
// 如果同时发送多条消息，当其中存在消息发送失败的情况，将返回 error。
func (m *Messenger) SendRawSync(msgs ...*sarama.ProducerMessage) error {
	return m.NewSender().SendRawSync(msgs...)
}

// HandleConsumeError 挂载“消息消费错误”的监听函数。当消费过程中出现错误，监听函数将在一个新协程中被执行。
//
// 默认情况：如果不挂载监听函数，错误将以 log 形式输出。
//
// 注意：在监听函数中不应该进行任何多协程不安全的行为。
func (m *Messenger) HandleConsumeError(handler func(err error)) {
	m.consumeErrorHandler = handler
}

// HandleProduceAsyncError 挂载“消息异步发送错误”的监听函数。当异步发送过程中出现错误，监听函数将在一个新协程中被执行。
//
// 默认情况：如果不挂载监听函数，错误将以 log 形式输出。
//
// 注意：在监听函数中不应该进行任何多协程不安全的行为。
func (m *Messenger) HandleProduceAsyncError(handler func(err *sarama.ProducerError)) {
	m.produceAsyncErrorHandler = handler
}

// HandleProduceAsyncSuccess 挂载“消息异步发送成功”的监听函数。当异步消息最终发送成功时，监听函数将在一个新协程中被执行。
//
// 默认情况：如果不挂载监听函数，不会有任何事情发生。
//
// 注意：在监听函数中不应该进行任何多协程不安全的行为。
func (m *Messenger) HandleProduceAsyncSuccess(handler func(msg *sarama.ProducerMessage)) {
	m.produceAsyncSuccessHandler = handler
}

// HandleWarning 挂载报警函数。当 messenger 内部出现严重异常时（比如长时间内死信消息发送失败），将触发报警、执行报警函数。
//
// 默认情况：如果不挂载报警函数，报警信息将以 log 形式输出。
func (m *Messenger) HandleWarning(warning func(warning string)) {
	m.warning = warning
}

// CheckClosed 检查当前 messenger 实例是否已经关闭。如果已经关闭，则返回 true。
func (m *Messenger) CheckClosed() bool {
	return m.isClosed
}
