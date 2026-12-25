package kafka

import (
	"log"

	"github.com/IBM/sarama"
)

type defaultHandlers struct{}

// DefaultHandlers 包含了 messenger 默认的一些配置函数
var DefaultHandlers = defaultHandlers{}

// ConsumeErrorHandler 是消费错误的监听函数。当错误发生，将以日志的形式打印错误信息。
func (defaultHandlers) ConsumeErrorHandler(err error) {
	log.Printf("MESSENGER-ERROR: message consume failed: %v\n", err)
}

// ProduceAsyncErrorHandler 是异步发送错误的监听函数。当错误发生，将以日志的形式打印错误信息。
func (defaultHandlers) ProduceAsyncErrorHandler(err *sarama.ProducerError) {
	log.Printf("MESSENGER-ERROR: message produce failed: %v\n", err)
}

// ProduceAsyncSuccessHandler 是异步发送成功的监听函数，这是一个空函数，不会有任何行为。
func (defaultHandlers) ProduceAsyncSuccessHandler(msg *sarama.ProducerMessage) {
	// Do no thing
}

// Warning 是 messenger 内部错误的监听函数。当错误发生，将以日志的形式打印错误信息。
func (defaultHandlers) Warning(warning string) {
	log.Printf("MESSENGER-WARNING: %v\n", warning)
}
