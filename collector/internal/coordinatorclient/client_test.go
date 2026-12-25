package conn

import (
	"go.opentelemetry.io/collector/component"
	"go.opentelemetry.io/collector/pdata/pcommon"
	noopmetric "go.opentelemetry.io/otel/metric/noop"
	nooptrace "go.opentelemetry.io/otel/trace/noop"
	"go.uber.org/zap"
	"log"
	"math/rand"
	"testing"
	"time"
)

func TestCoordinatorClient_ReportSampledTraceId(t *testing.T) {
	type fields struct {
		coordinatorClient *CoordinatorClient
	}
	type args struct {
		sampledTraceIds []pcommon.TraceID
	}
	setting := component.TelemetrySettings{
		Logger:         zap.NewExample(),
		TracerProvider: nooptrace.NewTracerProvider(),
		MeterProvider:  noopmetric.NewMeterProvider(),
		Resource:       pcommon.NewResource(),
	}
	client, err := NewCoordinatorClient(setting.Logger, "localhost:50051")
	if err != nil {
		t.Fatal(err)
	}
	tests := []struct {
		name   string
		fields fields
		args   args
	}{
		{
			name: "ReportSampledTraceId",
			fields: fields{
				coordinatorClient: client,
			},
		},
	}
	for _, tt := range tests {
		t.Run(tt.name, func(t *testing.T) {
			for {
				c := tt.fields.coordinatorClient
				c.ReportSampledTraceId(getArgs(5))
				time.Sleep(1000 * time.Millisecond)
			}
		})
	}
}

func getArgs(num int) [][]byte {
	res := make([][]byte, num)
	for i := 0; i < num; i++ {
		tid := generateRandomTraceID()
		res[i] = tid[:]
	}
	return res
}

func generateRandomTraceID() pcommon.TraceID {
	var traceId pcommon.TraceID
	_, err := rand.Read(traceId[:]) // 使用 rand.Read 填充 TraceId
	if err != nil {
		log.Fatalf("Failed to generate TraceID: %v", err)
	}
	return traceId
}
