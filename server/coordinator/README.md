# Coordinator
提供回溯采样追溯traceId，配置动态下发能力。
使用GO grpc开源框架 [Kratos](https://github.com/go-kratos/kratos) 搭建。

# 架构
```
.
├── api
│    └── coord # proto服务接口定义
├── cmd
│    └── coordinator # 服务入口
├── configs
│    └── dev-config.yaml # 配置文件
├── go.mod
├── go.sum
├── internal 
│    ├── biz
│    ├── conf # 定义配置文件
│    ├── data # 数据源
│    ├── server # 注册grpc服务
│    └── service # 具体服务实现
├── openapi.yaml
└── third_party
    ├── README.md
    ├── errors
    ├── google
    ├── openapi
    └── validate
```

# 新增配置
修改internal/conf.proto , 以proto格式新增字段; 添加完成之后执行
```bash
make config
```

# 新增grpc服务&接口
在./api/coord 下新增或者修改proto文件，如AgentCollectorConfig.proto，然后执行
```bash
kratos proto client ./api/coord/AgentCollectorConfig.proto
```

# 构建
执行
```bash
make build
```