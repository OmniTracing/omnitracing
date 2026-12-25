//go:build integration

package service

import (
	"context"
	pb "github.com/omnitracing/omnitracing/server/coordinator/api/coord"
	"github.com/omnitracing/omnitracing/server/coordinator/internal/conf"
	"fmt"
	"github.com/go-kratos/kratos/v2/log"
	"github.com/redis/go-redis/v9"
	"gopkg.in/yaml.v3"
	"os"
	"testing"
)

func Test_testGetConfig(t *testing.T) {
	addr, pwd := testRedisAddr(t)
	bc := &conf.Application{
		Data: &conf.Data{
			Redis: &conf.Data_Redis{
				Addr:     addr,
				Password: pwd,
			},
		},
	}
	// 模拟启动拉取配置
	//reqScv := []*pb.ServiceConfigVersion{{
	//	ServicesName: "spring.boot.lyon.test",
	//	DVersion:     0,
	//	SVersion:     0,
	//}}
	//req := &pb.AgentCollectorConfigRequest{
	//	ServiceConfigVersions: reqScv,
	//	UpdateStaticConfig:    true,
	//}

	// 模拟多个服务拉取配置
	//reqScv := []*pb.ServiceConfigVersion{
	//	{
	//		ServicesName: "spring.boot.lyon.test",
	//		DVersion:     2,
	//		SVersion:     1,
	//	},
	//	{
	//		ServicesName: "spring.boot.lyon.test2",
	//		DVersion:     2,
	//		SVersion:     1,
	//	},
	//}
	//req := &pb.AgentCollectorConfigRequest{
	//	ServiceConfigVersions: reqScv,
	//	UpdateStaticConfig:    false,
	//}

	// 模拟配置不存在
	//reqScv := []*pb.ServiceConfigVersion{{
	//	ServicesName: "spring.boot.lyon.test4",
	//	DVersion:     0,
	//	SVersion:     0,
	//}}
	//req := &pb.AgentCollectorConfigRequest{
	//	ServiceConfigVersions: reqScv,
	//	UpdateStaticConfig:    true,
	//}

	// 模拟静态配置更新&立即更新
	reqScv := []*pb.ServiceConfigVersion{{
		ServicesName: "spring.boot.lyon.test3",
		DVersion:     1,
		SVersion:     1,
	}}
	req := &pb.AgentCollectorConfigRequest{
		ServiceConfigVersions: reqScv,
		UpdateStaticConfig:    true,
	}

	// 模拟配置不更新
	//reqScv := []*pb.ServiceConfigVersion{
	//	{
	//		ServicesName: "spring.boot.lyon.test2",
	//		DVersion:     42,
	//		SVersion:     27,
	//	},
	//	{
	//		ServicesName: "spring.boot.lyon.test",
	//		DVersion:     42,
	//		SVersion:     26,
	//	},
	//}
	//req := &pb.AgentCollectorConfigRequest{
	//	ServiceConfigVersions: reqScv,
	//	UpdateStaticConfig:    len(reqScv) == 1,
	//}

	agentCollectorConfigService := NewAgentCollectorConfigService(bc)
	response, err := agentCollectorConfigService.GetConfig(context.Background(), req)
	if err != nil {
		t.Errorf("AgentCollectorConfigService.GetConfig() error = %v", err)
		return
	}

	responseYamlData := make(map[string]interface{})
	err = yaml.Unmarshal(response.GetConfig(), &responseYamlData)
	if err != nil {
		t.Errorf("yaml unmarshal err: %v", err)
		return
	}
	t.Logf("responseYamlData: %v", responseYamlData)

	t.Logf("responseYamlData: %v, config:\n %s", response.ServiceConfigVersion, response.Config)
	t.Logf("responseYamlData: %v, reloadUpdate:\n %v", response.ServiceConfigVersion, response.ReloadUpdate)

	// 模拟动态配置更新
	//agentCollectorConfigService := NewAgentCollectorConfigService(bc)
	//reqScv := []*pb.ServiceConfigVersion{{
	//	ServicesName: "spring.boot.lyon.test",
	//	DVersion:     3,
	//	SVersion:     5,
	//}}

	// 模拟配置不存在
	//agentCollectorConfigService := NewAgentCollectorConfigService(bc)
	//reqScv := []*pb.ServiceConfigVersion{{
	//	ServicesName: "spring.boot.lyon.test2",
	//	DVersion:     3,
	//	SVersion:     5,
	//}}

	// todo 模拟多服务配置更新
}

func Test_SaveConfigToRedis(t *testing.T) {
	addr, pwd := testRedisAddr(t)
	rdb := redis.NewClient(&redis.Options{
		Addr:     addr,
		Password: pwd,
		DB:       0,
	})
	dynamicConfig, err := os.ReadFile("../../collector-configs/agent-collector-default-dynamic-config.yaml")
	if err != nil {
		t.Errorf("ReadFile error:%v", err)
		return
	}
	staticConfig, err := os.ReadFile("../../collector-configs/agent-collector-default-static-config.yaml")
	if err != nil {
		t.Errorf("ReadFile error:%v", err)
		return
	}
	files := make(map[string]interface{})
	files["dynamicConfig"] = dynamicConfig
	files["staticConfig"] = staticConfig
	files["dynamicVersion"] = 1
	files["staticVersion"] = 1
	files["reloadUpdate"] = "true"

	//appName := "recommendation"
	appNames := []string{
		//"accounting",
		//"ad",
		//"cart",
		//"currency",
		//"email",
		//"flagd"
		//"flagd-ui",
		//"fraud-detection",
		//"frontend",
		//"frontend-proxy",
		//"image-provider",
		//"kafka",
		//"load-generator",
		//"payment",
		//"product-catalog",
		//"quote",
		//"recommendation",
		//"shipping",
		//"valkey-cart",
		//"checkout",
		"spring.boot.lyon.test2",
	}

	//files := make(map[string]interface{})
	//files["dynamicConfig"] = dynamicConfig
	//files["staticConfig"] = staticConfig
	//files["dynamicVersion"] = 10
	//files["staticVersion"] = 1
	//files["reloadUpdate"] = "false"
	//
	//appName := "telemetrygen"
	for _, name := range appNames {
		key := fmt.Sprintf("collector:config:%s:%s", name, "local")
		rdb.HSet(t.Context(), key, files)
	}

	//files["dynamicVersion"] = 1
	//files["staticVersion"] = 1
	//rdb.HSet(t.Context(), "collector:default:config", files)

}

func Test_ScanKeyRedis(t *testing.T) {
	addr, pwd := testRedisAddr(t)
	rdb := redis.NewClient(&redis.Options{
		Addr:     addr,
		Password: pwd,
		DB:       0,
	})
	keys, err := ScanAllZSetKey(rdb)
	if err != nil {
		t.Errorf("ScanAllZSetKey() error:%v", err)
		return
	}
	count := int64(0)
	for _, key := range keys {
		res := rdb.ZCard(t.Context(), key)
		log.Infof("res:%v", res)
		count += res.Val()
	}
	log.Infof("count:%v", count)

	t.Logf("keyLen : %d, keys: %v", len(keys), keys)

}

func ScanAllZSetKey(client *redis.Client) ([]string, error) {
	TidZSetKeyPrefix := "coordinator.tid.zset"
	res := make([]string, 0)
	var cursor uint64

	for {
		var keys []string
		var err error
		//扫描所有key，每次20条
		keys, cursor, err = client.Scan(context.Background(), cursor, TidZSetKeyPrefix+"*", 50).Result()
		if err != nil {
			fmt.Println("redis scanAllZSetKey error: ", err)
			return nil, err
		}
		res = append(res, keys...)

		if cursor == 0 {
			break
		}
	}
	return res, nil
}
