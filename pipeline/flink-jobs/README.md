
## 工程介绍
### alerthub-event-cdc
负责将alertHub应用中的告警事件数据从mysql同步至es中

### alerthub-incident-cdc
负责将alertHub应用中的故障数据从mysql同步至es中

### alerthub-log-consumer
负责消费error日志的Kafka消息，加工后给下游处理

### jaeger-trace-processor
负责监听可观测平台的jaeger格式数据，进行处理后写入到nebula中

### otlp-trace-processor
负责监听可观测平台的otlp格式数据，进行处理后写入到nebula中

### frontend-rpt-processor
负责接收所有应用层的埋点上报请求，然后转发给下游处理


