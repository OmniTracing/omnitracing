package main

import (
	"flag"
	"fmt"
	"github.com/ccfos/nightingale/v6/center"
	"github.com/ccfos/nightingale/v6/pkg/osx"
	"github.com/ccfos/nightingale/v6/pkg/version"
	"github.com/toolkits/pkg/logger"
	"log"
	"os"
	"os/signal"
	"syscall"

	"github.com/toolkits/pkg/net/tcpx"
	"github.com/toolkits/pkg/runner"
)

var (
	showVersion = flag.Bool("version", false, "Show version.")
	configDir   = flag.String("configs", osx.GetEnv("N9E_CONFIGS", "etc"), "Specify configuration directory.(env:N9E_CONFIGS)")
	cryptoKey   = flag.String("crypto-key", "", "Specify the secret key for configuration file field encryption.")
)

func main() {
	flag.Parse()

	if *showVersion {
		fmt.Println(version.Version)
		os.Exit(0)
	}

	tcpx.WaitHosts()

	cleanFunc, err := center.Initialize(*configDir, *cryptoKey)
	if err != nil {
		log.Fatalln("failed to initialize:", err)
	}
	logger.Infof("main start success")
	logger.Infof("main N9E_CONFIGS etc: %+v", osx.GetEnv("N9E_CONFIGS", "etc"))
	logger.Infof("main Initialize configDir: %+v", *configDir)
	printEnv()

	code := 1
	sc := make(chan os.Signal, 1)
	signal.Notify(sc, syscall.SIGHUP, syscall.SIGINT, syscall.SIGTERM, syscall.SIGQUIT)
EXIT:
	for {
		sig := <-sc
		fmt.Println("received signal:", sig.String())
		switch sig {
		case syscall.SIGQUIT, syscall.SIGTERM, syscall.SIGINT:
			code = 0
			break EXIT
		case syscall.SIGHUP:
			// reload configuration?
		default:
			break EXIT
		}
	}

	cleanFunc()
	fmt.Println("process exited")
	os.Exit(code)
}

func printEnv() {
	runner.Init()
	logger.Infof("main runner.cwd:", runner.Cwd)
	logger.Infof("main runner.hostname:", runner.Hostname)
	logger.Infof("main runner.fd_limits:", runner.FdLimits())
	logger.Infof("main runner.vm_limits:", runner.VMLimits())
}
