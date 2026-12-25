package kafka

import (
	"github.com/IBM/sarama"
	"time"
)

// SendBuilder 是 messenger 发送消息的构造器，提供了更多的发送配置
type SendBuilder struct {
	m *Messenger

	withTTL bool
	ttl     time.Duration
}

func newSendBuilder(m *Messenger) *SendBuilder {
	s := &SendBuilder{}
	s.m = m
	return s
}

// WithTTL 为消息设置超时时间。在消费过程中，超时的消息将取消消费、直接发往死信队列。
//
//	m.NewSender().WithTTL(time.Hour * 1).Send("topic", []byte("message-1"), []byte("message-2"))
//
// 注意：消息超时依赖客户端的实现，并不是 Kafka 提供的自带功能，也不存在于 Kafka 协议。为了让消息超时正常工作，消费者也必须使用 Messenger 公共库，不能使用其他实现。
func (s *SendBuilder) WithTTL(ttl time.Duration) *SendBuilder {
	s.withTTL = true
	s.ttl = ttl
	return s
}

// Send 以异步的方式批量发送消息。这个函数提供了良好性能，是消息发送的推荐方法。
//
//	m.NewSend().Send("topic", []byte("message-1"), []byte("message-2"))
//
//	m.NewSend().WithTTL(time.Hour * 1).Send("topic", []byte("message-1"), []byte("message-2"))
//
// 你还可以利用 messenger 实例的 HandleProduceAsyncSuccess 和 HandleProduceAsyncError 来监听异步发送的成功和错误。
//
// 注意： 因为发送过程是异步的，当这个函数返回时，并不代表消息已经发送成功（可能正在排队发送）。如果你希望同步发送，可以使用 SendSync。
func (s *SendBuilder) Send(topic string, values ...[]byte) {
	msgs := buildMessages(topic, values...)
	s.SendRaw(msgs...)
}

// SendSync 以同步的方式发送消息。
//
//	err := m.NewSender().SendSync("topic", []byte("message-1"), []byte("message-2"))
//
// 理想情况下，只有当 kafka broker 接受到消息后，这个函数才会返回。
// 如果同时发送多条消息，当其中存在消息发送失败的情况，将返回 error。
func (s *SendBuilder) SendSync(topic string, values ...[]byte) error {
	msgs := buildMessages(topic, values...)
	return s.SendRawSync(msgs...)
}

// SendRaw 以异步的方式批量发送消息。这个函数提供了良好性能，是消息发送的推荐方法。
//
//	m.NewSender().SendRaw(&sarama.ProducerMessage{
//		Topic: "topic",
//		Value: sarama.ByteEncoder(buf),
//	})
//
// 你还可以利用 messenger 实例的 HandleProduceAsyncSuccess 和 HandleProduceAsyncError 来监听异步发送的成功和错误。
//
// 注意： 因为发送过程是异步的，当这个函数返回时，并不代表消息已经发送成功（可能正在排队发送）。如果你希望同步发送，可以使用 SendRawSync。
func (s *SendBuilder) SendRaw(msgs ...*sarama.ProducerMessage) {
	s.populateConfig(msgs...)

	for _, msg := range msgs {
		s.m.Producer.Input() <- msg
	}
}

// SendRawSync 以同步的方式发送消息。
//
//	err := m.NewSender().SendRawSync(&sarama.ProducerMessage{
//		Topic: "topic",
//		Value: sarama.ByteEncoder(buf),
//	})
//
// 理想情况下，只有当 kafka broker 接受到消息后，这个函数才会返回。
// 如果同时发送多条消息，当其中存在消息发送失败的情况，将返回 error。
func (s *SendBuilder) SendRawSync(msgs ...*sarama.ProducerMessage) error {
	s.populateConfig(msgs...)

	return s.m.SyncProducer.SendMessages(msgs)
}

func (s *SendBuilder) populateConfig(msgs ...*sarama.ProducerMessage) {
	if s.withTTL {
		header := sarama.RecordHeader{
			Key:   []byte("TTL"),
			Value: []byte(s.ttl.String()),
		}
		for _, msg := range msgs {
			msg.Headers = append(msg.Headers, header)
		}
	}
}

func buildMessages(topic string, bufs ...[]byte) []*sarama.ProducerMessage {
	msgs := []*sarama.ProducerMessage{}
	for _, buf := range bufs {
		msg := &sarama.ProducerMessage{
			Topic: topic,
			Value: sarama.ByteEncoder(buf),
		}
		msgs = append(msgs, msg)
	}
	return msgs
}
