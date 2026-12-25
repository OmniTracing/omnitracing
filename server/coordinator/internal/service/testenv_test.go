//go:build integration

package service

import (
	"os"
	"testing"
)

// testRedisAddr 返回集成测试用的 Redis 地址；未设置 COORDINATOR_TEST_REDIS_ADDR 时报错提示。
//
// 背景：这些用例原先硬编码内网 Redis（地址与密码写死在源码中），
// 在任何非内网环境都必然失败——这正是试点阶段 Test_SaveConfigToRedis /
// Test_ScanKeyRedis 失败的根因。改为环境变量驱动后，使用 -tags=integration 运行。
func testRedisAddr(t *testing.T) (addr, password string) {
	t.Helper()
	addr = os.Getenv("COORDINATOR_TEST_REDIS_ADDR")
	if addr == "" {
		t.Fatalf("集成测试：请先设置 COORDINATOR_TEST_REDIS_ADDR（如 localhost:6379）再运行 go test -tags=integration ./...")
	}
	return addr, os.Getenv("COORDINATOR_TEST_REDIS_PASSWORD")
}
