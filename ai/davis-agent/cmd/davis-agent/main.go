package main

import (
	"context"
	"errors"
	"flag"
	"log/slog"
	"net/http"
	"os"
	"os/signal"
	"syscall"
	"time"

	"github.com/omnitracing/omnitracing/ai/davis-agent/internal/agent"
	"github.com/omnitracing/omnitracing/ai/davis-agent/internal/config"
	"github.com/omnitracing/omnitracing/ai/davis-agent/internal/server"
)

func main() {
	confPath := flag.String("conf", "config/config.yaml", "path to davis-agent YAML config")
	flag.Parse()

	logger := slog.New(slog.NewJSONHandler(os.Stdout, &slog.HandlerOptions{Level: slog.LevelInfo}))
	slog.SetDefault(logger)

	cfg, err := config.Load(*confPath)
	if err != nil {
		slog.Error("failed to load configuration", "err", err)
		os.Exit(1)
	}

	ctx, stop := signal.NotifyContext(context.Background(), syscall.SIGINT, syscall.SIGTERM)
	defer stop()

	rt, err := agent.NewRuntime(ctx, cfg, agent.Options{})
	if err != nil {
		slog.Error("failed to initialize davis-agent runtime", "err", err)
		os.Exit(1)
	}
	defer rt.Close(context.Background())

	srv := &http.Server{
		Addr:              cfg.Server.Addr,
		Handler:           server.NewHandler(rt),
		ReadHeaderTimeout: time.Duration(cfg.Server.ReadHeaderTimeoutSeconds) * time.Second,
	}

	go func() {
		slog.Info("davis-agent listening",
			"addr", cfg.Server.Addr,
			"model", cfg.LLM.Model,
			"llmBaseUrl", cfg.LLM.BaseURL,
			"llmConfigured", rt.HasLLM(),
			"mcpEndpoint", cfg.MCP.Endpoint,
		)
		if serveErr := srv.ListenAndServe(); serveErr != nil && !errors.Is(serveErr, http.ErrServerClosed) {
			slog.Error("http server failed", "err", serveErr)
			os.Exit(1)
		}
	}()

	<-ctx.Done()
	shutdownCtx, cancel := context.WithTimeout(context.Background(), 10*time.Second)
	defer cancel()
	_ = srv.Shutdown(shutdownCtx)
	slog.Info("davis-agent stopped gracefully")
}
