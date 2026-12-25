package conn

import (
	"go.uber.org/zap"
	"google.golang.org/grpc/connectivity"
	"testing"
	"time"
)

func TestRandomLoadBalancePool_randomSwitch(t *testing.T) {
	type fields struct {
		RandomLoadBalancePool Pool
	}
	zap.NewExample()
	pool, err := GetConnPool(zap.NewExample(), "localhost:50051")
	if err != nil {
		t.Fatal(err)
	}

	tests := []struct {
		name   string
		fields fields
	}{
		{
			name: "random load balance pool",
			fields: fields{
				RandomLoadBalancePool: pool,
			},
		},
	}
	for _, tt := range tests {
		t.Run(tt.name, func(t *testing.T) {
			p := tt.fields.RandomLoadBalancePool
			stop := false
			timeout := false
			go func() {
				time.Sleep(time.Second * 50)
				timeout = true
				p.Close()
			}()
			for !stop {
				conn := p.Get()
				time.Sleep(time.Second * 1)
				if timeout && conn.GetState() == connectivity.Shutdown {
					stop = true
					t.Logf("time out, conn.GetState() = %v", conn.GetState())
					continue
				}

				if conn.GetState() == connectivity.Shutdown {
					t.Errorf("conn.GetState() = %v, want Ready", conn.GetState())
					stop = true
				}
				//time.Sleep(time.Millisecond * 100)
			}
		})
	}
}
