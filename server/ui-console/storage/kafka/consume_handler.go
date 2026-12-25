package kafka

import (
	"fmt"
	"github.com/IBM/sarama"
	"log"
	"time"
)

type consumeHandler struct {
	messenger        *Messenger
	handle           func(msg *sarama.ConsumerMessage) error
	deadletterSuffix string
	maxRetries       int
	retriesInterval  time.Duration
	warning          func(warning string)
}

// Setup 监听消费开始
func (consumeHandler) Setup(_ sarama.ConsumerGroupSession) error {
	return nil
}

// Cleanup 监听消费结束
func (consumeHandler) Cleanup(_ sarama.ConsumerGroupSession) error {
	return nil
}

// ConsumeClaim 消费 message claim
func (h consumeHandler) ConsumeClaim(sess sarama.ConsumerGroupSession, claim sarama.ConsumerGroupClaim) error {
	for msg := range claim.Messages() {
		// check the message ttl
		if isMsgOutdated(msg) {
			h.sendDeadLetter(msg)
			sess.MarkMessage(msg, "")
			continue
		}

		// consume the message
		err := h.handleMessage(msg)
		if err != nil {
			go h.messenger.consumeErrorHandler(err)
			h.sendDeadLetter(msg)
		}
		sess.MarkMessage(msg, "")
	}
	return nil
}

func (h consumeHandler) handleMessage(msg *sarama.ConsumerMessage) error {
	var err error
RETRY_LOOP:
	for i := 0; i <= h.maxRetries; i++ {
		err = h.handle(msg)
		if err == nil {
			break RETRY_LOOP
		}
		time.Sleep(h.retriesInterval)
	}
	return err
}

func (h consumeHandler) sendDeadLetter(rawMsg *sarama.ConsumerMessage) {
	deadletter := &sarama.ProducerMessage{
		Topic: rawMsg.Topic + h.deadletterSuffix,
		Value: sarama.ByteEncoder(rawMsg.Value),
	}

	failedCount := 0
	for {
		err := h.messenger.SendRawSync(deadletter)
		if err == nil {
			break
		}
		failedCount++
		if failedCount > 100 {
			h.warning(fmt.Sprintf("deadletter send failed: %v\n", err))
			failedCount = 0
		}
		log.Println("send deadletter failed, retry after 10 seconds")
		time.Sleep(10 * time.Second)
	}
}

func getHeaderValue(msg *sarama.ConsumerMessage, key string) string {
	for _, header := range msg.Headers {
		if key == string(header.Key) {
			return string(header.Value)
		}
	}
	return ""
}

func isMsgOutdated(msg *sarama.ConsumerMessage) bool {
	ttlStr := getHeaderValue(msg, "TTL")
	if ttlStr == "" {
		return false
	}
	ttl, err := time.ParseDuration(ttlStr)
	if err != nil {
		return false
	}
	expireTime := msg.Timestamp.Add(ttl)
	return expireTime.Before(time.Now())
}
