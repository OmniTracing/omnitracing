package main

import (
	"flag"
	"github.com/go-kratos/kratos/v2/transport/http"
	"go.uber.org/zap"
	"go.uber.org/zap/zapcore"
	"os"
	"time"

	"github.com/omnitracing/omnitracing/server/coordinator/internal/conf"
	kratoszap "github.com/go-kratos/kratos/contrib/log/zap/v2"
	"github.com/go-kratos/kratos/v2"
	"github.com/go-kratos/kratos/v2/config"
	"github.com/go-kratos/kratos/v2/config/file"
	"github.com/go-kratos/kratos/v2/log"
	"github.com/go-kratos/kratos/v2/transport/grpc"
	_ "go.uber.org/automaxprocs"
)

// go build -ldflags "-X main.Version=x.y.z"
var (
	// Name is the name of the compiled software.
	Name string
	// Version is the version of the compiled software.
	Version string
	// flagconf is the config flag.
	flagconf string

	id, _ = os.Hostname()
)

func init() {
	flag.StringVar(&flagconf, "conf", "./config", "config path, eg: -conf config.yaml")
}

func newApp(logger log.Logger, gs *grpc.Server, hs *http.Server) *kratos.App {
	return kratos.New(
		kratos.ID(id),
		kratos.Name(Name),
		kratos.Version(Version),
		kratos.Metadata(map[string]string{}),
		kratos.Logger(logger),
		kratos.Server(
			gs,
			hs,
		),
	)
}

func initLogger(conf *conf.Application) {
	logFileName := "coordinator.log"
	if conf.Log.FileName != "" {
		logFileName = conf.Log.FileName
	}
	f, err := os.OpenFile(logFileName, os.O_CREATE|os.O_WRONLY|os.O_APPEND, 0666)
	if err != nil {
		log.Error("init logger failed", err.Error())
	}

	level, err := zapcore.ParseLevel(conf.Log.Level)
	if err != nil {
		log.Error("init logger failed", err.Error())
		level = zapcore.InfoLevel
	}

	writeFilerSyncer := zapcore.AddSync(f)
	consoleWriteSyncer := zapcore.AddSync(os.Stdout)

	encoderConfig := zap.NewProductionEncoderConfig()
	encoderConfig.TimeKey = "ts"
	encoderConfig.EncodeTime = zapcore.TimeEncoderOfLayout(time.RFC3339Nano)

	encoder := zapcore.NewJSONEncoder(encoderConfig)
	fileCore := zapcore.NewCore(encoder, writeFilerSyncer, level)
	stdoutCore := zapcore.NewCore(encoder, consoleWriteSyncer, level)
	core := zapcore.NewTee(stdoutCore, fileCore)
	z := zap.New(core)
	logger := log.With(kratoszap.NewLogger(z))
	log.SetLogger(logger)

}

func initConfig() *conf.Application {
	// 先读取文件配置
	c := config.New(
		config.WithSource(
			file.NewSource(flagconf),
		),
	)
	defer c.Close()

	if err := c.Load(); err != nil {
		panic(err)
	}

	var fcb conf.CoordConfig
	if err := c.Scan(&fcb); err != nil {
		panic(err)
	}
	// 配置只来自文件（K8s ConfigMap 挂载）；原 Apollo source 已移除
	return fcb.Application
}

func main() {
	flag.Parse()

	confBootstrap := initConfig()

	initLogger(confBootstrap)

	app, cleanup, err := wireApp(confBootstrap, log.GetLogger())
	if err != nil {
		panic(err)
	}
	defer cleanup()

	// start and wait for stop signal
	if err := app.Run(); err != nil {
		panic(err)
	}
}
