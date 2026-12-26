package main

import (
	"bufio"
	"context"
	"flag"
	"fmt"
	"os"
	"os/signal"
	"strings"
	"syscall"

	"github.com/google/uuid"
	"github.com/omnitracing/omnitracing/ai/davis-agent/internal/agent"
	"github.com/omnitracing/omnitracing/ai/davis-agent/internal/agui"
	"github.com/omnitracing/omnitracing/ai/davis-agent/internal/config"
)

func main() {
	confPath := flag.String("conf", "config/config.yaml", "path to config file")
	prompt := flag.String("prompt", "", "single-turn diagnosis prompt (omit for interactive REPL)")
	mcpURL := flag.String("mcp", "", "override data-api-server MCP endpoint URL")
	sessionID := flag.String("session", "", "conversation session ID")
	flag.Parse()

	cfg, err := config.Load(*confPath)
	if err != nil {
		fmt.Fprintf(os.Stderr, "load config failed: %v\n", err)
		os.Exit(1)
	}
	if strings.TrimSpace(*mcpURL) != "" {
		cfg.MCP.Endpoint = strings.TrimSpace(*mcpURL)
	}

	ctx, stop := signal.NotifyContext(context.Background(), syscall.SIGINT, syscall.SIGTERM)
	defer stop()

	rt, err := agent.NewRuntime(ctx, cfg, agent.Options{})
	if err != nil {
		fmt.Fprintf(os.Stderr, "init davis runtime failed: %v\n", err)
		os.Exit(1)
	}
	defer rt.Close(context.Background())

	convID := strings.TrimSpace(*sessionID)
	if convID == "" {
		convID = "cli-" + uuid.NewString()
	}

	if strings.TrimSpace(*prompt) != "" {
		if err := runSingleTurn(ctx, rt, convID, *prompt); err != nil {
			fmt.Fprintf(os.Stderr, "\nerror: %v\n", err)
			os.Exit(1)
		}
		return
	}
	runREPL(ctx, rt, convID)
}

func runSingleTurn(ctx context.Context, rt *agent.Runtime, convID, prompt string) error {
	req := agent.ChatRequest{
		ConversationID: convID,
		UserID:         "cli-operator",
		Message:        prompt,
	}
	err := rt.ChatStream(ctx, req, printCLIEvent)
	fmt.Println()
	return err
}

func runREPL(ctx context.Context, rt *agent.Runtime, convID string) {
	fmt.Printf("Davis SRE Agent CLI (session=%s)\nType 'exit' or 'quit' to leave.\n\n", convID)
	scanner := bufio.NewScanner(os.Stdin)
	for {
		fmt.Print("sre> ")
		if !scanner.Scan() {
			return
		}
		line := strings.TrimSpace(scanner.Text())
		if line == "" {
			continue
		}
		if line == "exit" || line == "quit" {
			return
		}
		if err := runSingleTurn(ctx, rt, convID, line); err != nil {
			fmt.Fprintf(os.Stderr, "turn error: %v\n", err)
		}
		fmt.Println()
	}
}

func printCLIEvent(ev agui.Event) error {
	switch ev.Type {
	case agui.TypeToolCallStart:
		fmt.Fprintf(os.Stderr, "\n[TOOL ▶ %s] ", ev.ToolCallName)
	case agui.TypeToolCallArgs:
		fmt.Fprintf(os.Stderr, "args=%s\n", ev.Delta)
	case agui.TypeToolCallResult:
		status := "OK"
		if ev.IsError {
			status = "ERR"
		}
		fmt.Fprintf(os.Stderr, "[TOOL ✓ %s (%s, %dms)]\n", ev.ToolCallName, status, ev.DurationMs)
	case agui.TypeTextMessageContent:
		fmt.Print(ev.Delta)
	case agui.TypeRunError:
		fmt.Fprintf(os.Stderr, "\n[RUN_ERROR] %s\n", ev.Delta)
	}
	return nil
}
