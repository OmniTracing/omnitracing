module github.com/omnitracing/omnitracing/collector/confmap/provider/coordinatorprovider

go 1.24.1

require (
	go.opentelemetry.io/collector/confmap v1.32.0
	go.uber.org/zap v1.27.0
)

require (
	github.com/go-viper/mapstructure/v2 v2.2.1 // indirect
	github.com/gobwas/glob v0.2.3 // indirect
	github.com/hashicorp/go-version v1.7.0 // indirect
	github.com/knadh/koanf/maps v0.1.2 // indirect
	github.com/knadh/koanf/providers/confmap v1.0.0 // indirect
	github.com/knadh/koanf/v2 v2.2.0 // indirect
	github.com/mitchellh/copystructure v1.2.0 // indirect
	github.com/mitchellh/reflectwalk v1.0.2 // indirect
	go.uber.org/multierr v1.11.0 // indirect
	golang.org/x/net v0.39.0 // indirect
	golang.org/x/sys v0.32.0 // indirect
	golang.org/x/text v0.24.0 // indirect
	google.golang.org/genproto/googleapis/rpc v0.0.0-20250218202821-56aae31c358a // indirect
	google.golang.org/grpc v1.72.1 // indirect
	google.golang.org/protobuf v1.36.6 // indirect
	sigs.k8s.io/yaml v1.4.0 // indirect
)

require (
	github.com/omnitracing/omnitracing/collector/internal/coordinatorclient v1.24.1
	go.opentelemetry.io/collector/featuregate v1.32.0
	gopkg.in/yaml.v3 v3.0.1
)

replace github.com/omnitracing/omnitracing/collector/internal/coordinatorclient => ../../../internal/coordinatorclient

require github.com/omnitracing/omnitracing/collector/processor/retroactivesamplingprocessor v1.24.1 // indirect

replace github.com/omnitracing/omnitracing/collector/processor/retroactivesamplingprocessor => ../../../processor/retroactivesamplingprocessor
