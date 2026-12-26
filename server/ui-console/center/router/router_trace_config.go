package router

import (
	"encoding/json"
	"fmt"
	"github.com/ccfos/nightingale/v6/models/agent_collector"
	"github.com/gin-gonic/gin"
	"github.com/toolkits/pkg/ginx"
)

type publishRequest struct {
	Config    []json.RawMessage `json:"config"`
	Scope     string            `json:"scope"`
	TargetId  string            `json:"target_id"`
	Namespace string            `json:"namespace"`
}

type samplingPolicyRecord struct {
	Version  string         `json:"version"`
	TargetId string         `json:"target_id"`
	Updater  string         `json:"updater"`
	UpdateAt int64          `json:"update_at"`
	Polices  []recordPolicy `json:"policies"`
}

type recordPolicy struct {
	Name       string `json:"name"`
	PolicyType string `json:"policy_type"`
	Status     string `json:"status"`
}

func (rt *Router) agentCollectorConfigUpdate(c *gin.Context) {
	username := c.MustGet("username").(string)

	var agentCollectorConfig *agent_collector.AgentCollectorConfig
	ginx.BindJSON(c, &agentCollectorConfig)

	agentCollectorConfig.Modifier = username

	err := agent_collector.UpdateAgentConfig(rt.Ctx, agentCollectorConfig)
	if err != nil {
		ginx.NewRender(c).Message(err.Error())
		return
	}

	ginx.NewRender(c).Message("")
}

func (rt *Router) agentCollectorConfigGetLast(c *gin.Context) {
	//todo 静态配置 添加权限校验
	serviceName := ginx.QueryStr(c, "service_name")
	configType := ginx.QueryStr(c, "type")
	namespace := ginx.QueryStr(c, "namespace")

	if serviceName == "" || configType == "" {
		ginx.NewRender(c).Message(fmt.Sprintf("获取配置失败,服务名或类型为空"))
		return
	}
	agentCollectorConfig, err := agent_collector.AgentCollectorConfigGetLast(rt.Ctx, serviceName, configType, namespace)
	if err != nil {
		ginx.NewRender(c).Message(fmt.Sprintf("获取配置失败,err: %s", err.Error()))
		return
	}

	// 服务配置不存在，获取默认配置
	if agentCollectorConfig == nil {
		var cfgContent string
		if configType == agent_collector.DynamicConfig {
			cfgContent = agent_collector.GetAgentCollectorDefaultDynamicConfig()
		} else {
			cfgContent = agent_collector.GetAgentCollectorDefaultStaticConfig()
		}
		agentCollectorConfig = &agent_collector.AgentCollectorConfig{
			ServiceName:   serviceName,
			ConfigType:    configType,
			ConfigContent: cfgContent,
		}
	}

	agentCollectorConfig.SetVersion()
	ginx.NewRender(c).Data(agentCollectorConfig, nil)
}

func (rt *Router) agentCollectorConfigRecord(c *gin.Context) {
	serviceName := ginx.QueryStr(c, "service_name")
	configType := ginx.QueryStr(c, "type")
	namespace := ginx.QueryStr(c, "namespace")
	if serviceName == "" || configType == "" {
		ginx.NewRender(c).Message(fmt.Sprintf("获取配置失败,服务名或类型为空"))
		return
	}
	err := checkNamespace(namespace)
	if err != nil {
		ginx.NewRender(c).Message(err.Error())
		return
	}

	configLst, err := agent_collector.AgentCollectorConfigGets(rt.Ctx, serviceName, configType, namespace)
	if err != nil {
		ginx.NewRender(c).Message(fmt.Sprintf("获取配置变更记录失败,err: %s", err.Error()))
		return
	}
	for _, config := range configLst {
		config.SetVersion()
	}
	ginx.NewRender(c).Data(configLst, nil)
}

func (rt *Router) getTraceMonitorQueryQL(c *gin.Context) {
	var queryQlLst []agent_collector.TraceAgentMonitorQueryQl
	namespace := ginx.QueryStr(c, "namespace")
	err := checkNamespace(namespace)
	if err != nil {
		ginx.NewRender(c).Message(err.Error())
		return
	}
	var queryQlMap = make(map[string][]agent_collector.TraceAgentMonitorQueryQl)

	if rt.ApolloProperties.TraceMonitorQueryQLJson != "" {
		err := json.Unmarshal([]byte(rt.ApolloProperties.TraceMonitorQueryQLJson), &queryQlMap)
		if err != nil {
			ginx.NewRender(c).Message("", err.Error())
			return
		}
	}
	if qls, ok := queryQlMap[namespace]; ok {
		queryQlLst = qls
	} else {
		queryQlLst = []agent_collector.TraceAgentMonitorQueryQl{}
	}
	ginx.NewRender(c).Data(queryQlLst, nil)
}

func (rt *Router) publishSamplingPolicy(c *gin.Context) {
	username := c.MustGet("username").(string)

	var req publishRequest
	ginx.BindJSON(c, &req)

	configJson, err := json.Marshal(req.Config)
	if err != nil {
		ginx.NewRender(c).Message(err.Error())
		return
	}

	if req.Namespace == "" {
		ginx.NewRender(c).Message("namespace is empty")
		return
	}

	if req.Scope == "" {
		ginx.NewRender(c).Message("scope is empty")
		return
	}

	if req.Scope == string(agent_collector.PolicyScopeService) && req.TargetId == "" {
		ginx.NewRender(c).Message("targetId is empty")
		return
	}

	err = agent_collector.PublishSamplingPolicy(rt.Ctx, string(configJson), username, req.Scope, req.TargetId, req.Namespace)
	if err != nil {
		ginx.NewRender(c).Message(err.Error())
		return
	}

	ginx.NewRender(c).Message("")
}

func (rt *Router) genSamplingDescribe(c *gin.Context) {
	_ = c.MustGet("username").(string)

	var req publishRequest
	ginx.BindJSON(c, &req)

	configJson, err := json.Marshal(req.Config)
	if err != nil {
		ginx.NewRender(c).Message(err.Error())
		return
	}

	polices, err := agent_collector.JSONToPolicies(string(configJson))
	if err != nil {
		ginx.NewRender(c).Message(err.Error())
		return
	}

	describe := make([]string, 0)

	for _, police := range polices {
		describe = append(describe, police.GenDescription())
	}

	ginx.NewRender(c).Data(describe, nil)
}

func (rt *Router) getSamplingPolicy(c *gin.Context) {
	scope := ginx.QueryStr(c, "scope")
	if scope == "" {
		ginx.NewRender(c).Message("scope is empty")
		return
	}
	namespace := ginx.QueryStr(c, "namespace")
	err := checkNamespace(namespace)
	if err != nil {
		ginx.NewRender(c).Message(err.Error())
		return
	}
	targetId := ginx.QueryStr(c, "targetId", "")
	if scope == string(agent_collector.PolicyScopeService) && targetId == "" {
		ginx.NewRender(c).Message("targetId is empty")
		return
	}

	policies, err := agent_collector.GetSamplingPolicy(rt.Ctx, scope, namespace, targetId)
	if err != nil {
		ginx.NewRender(c).Message(err.Error())
		return
	}
	for _, policy := range policies {
		policy.GenDescription()
	}

	ginx.NewRender(c).Data(policies, nil)
}

func (rt *Router) listSamplingPolicyRecored(c *gin.Context) {
	scope := ginx.QueryStr(c, "scope")
	if scope == "" {
		ginx.NewRender(c).Message("scope is empty")
		return
	}
	namespace := ginx.QueryStr(c, "namespace")
	err := checkNamespace(namespace)
	if err != nil {
		ginx.NewRender(c).Message(err.Error())
		return
	}
	targetId := ginx.QueryStr(c, "targetId", "")
	if scope == string(agent_collector.PolicyScopeService) && targetId == "" {
		ginx.NewRender(c).Message("targetId is empty")
		return
	}
	pageNo := ginx.QueryInt(c, "pageNo", 1)
	pageSize := ginx.QueryInt(c, "pageSize", 10)

	agentConfig, count, err := agent_collector.ListSamplingPolicyRecord(rt.Ctx, namespace, targetId, pageNo, pageSize)
	if err != nil {
		ginx.NewRender(c).Message(err.Error())
		return
	}
	recordRes := make([]samplingPolicyRecord, 0)
	for _, config := range agentConfig {
		polices, err := agent_collector.JSONToPolicies(config.ConfigContent)
		if err != nil {
			ginx.NewRender(c).Message(err.Error())
			return
		}

		// 将polices转换为samplingPolicyRecord里的Polices
		recordPolices := make([]recordPolicy, 0)
		for _, policy := range polices {
			recordPolices = append(recordPolices, recordPolicy{
				Name:       policy.GetName(),
				PolicyType: string(policy.GetType()),
				Status:     string(policy.GetStatus()),
			})
		}
		config.SetVersion()
		recordRes = append(recordRes, samplingPolicyRecord{
			Version:  config.VersionStr,
			TargetId: config.ServiceName,
			Updater:  config.Modifier,
			UpdateAt: config.UpdateAt.Unix(),
			Polices:  recordPolices,
		})
	}
	ginx.NewRender(c).Data(gin.H{
		"list":  recordRes,
		"total": count,
	}, nil)
}

func (rt *Router) saveSamplingPolicyDraft(c *gin.Context) {
	username := c.MustGet("username").(string)

	var req publishRequest
	ginx.BindJSON(c, &req)

	configJson, err := json.Marshal(req.Config)
	if err != nil {
		ginx.NewRender(c).Message(err.Error())
		return
	}

	if req.Namespace == "" {
		ginx.NewRender(c).Message("namespace is empty")
		return
	}

	if req.Scope == "" {
		ginx.NewRender(c).Message("scope is empty")
		return
	}

	if req.Scope == string(agent_collector.PolicyScopeService) && req.TargetId == "" {
		ginx.NewRender(c).Message("targetId is empty")
		return
	}

	err = agent_collector.SaveSamplingPolicyDraft(rt.Ctx, string(configJson), username, req.Scope, req.TargetId, req.Namespace)
	if err != nil {
		ginx.NewRender(c).Message(err.Error())
		return
	}

	ginx.NewRender(c).Message("")
}

func (rt *Router) getSamplingPolicyDraft(c *gin.Context) {
	scope := ginx.QueryStr(c, "scope")
	if scope == "" {
		ginx.NewRender(c).Message("scope is empty")
		return
	}
	namespace := ginx.QueryStr(c, "namespace")
	err := checkNamespace(namespace)
	if err != nil {
		ginx.NewRender(c).Message(err.Error())
		return
	}

	targetId := ginx.QueryStr(c, "targetId", "")
	if scope == string(agent_collector.PolicyScopeService) && targetId == "" {
		ginx.NewRender(c).Message("targetId is empty")
		return
	}

	policies, err := agent_collector.GetSamplingPolicyDraft(rt.Ctx, scope, namespace, targetId)
	if err != nil {
		ginx.NewRender(c).Message(err.Error())
		return
	}
	for _, policy := range policies {
		policy.GenDescription()
	}

	ginx.NewRender(c).Data(policies, nil)

}

func (rt *Router) getSampingPolicyType(c *gin.Context) {
	ginx.NewRender(c).Data(agent_collector.GetAllSamplingPolicyTypeOption(), nil)
}

func checkNamespace(namespace string) error {
	if namespace == "" {
		return fmt.Errorf("namespace is empty")
	}
	if namespace != agent_collector.NamespaceProd && namespace != agent_collector.NamespacePre && namespace != agent_collector.NamespaceGrey && namespace != agent_collector.NamespaceUat && namespace != agent_collector.NamespaceDemo {
		return fmt.Errorf("namespace is invalid")
	}
	return nil
}
