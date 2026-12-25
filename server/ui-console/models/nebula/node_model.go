package nebula

// 节点
type NodeModel struct {
	NodeId string     `json:"nodeId"`
	Data   NodeDetail `json:"data"`
}

type ServiceModel struct {
	ServiceId   string `json:"serviceId"`
	ServiceName string `json:"serviceName"`
}

// 节点详情
type NodeDetail struct {
	NodeName string `json:"nodeName"`
	NodeType string `json:"nodeType"`
	Icon     string `json:"icon"`
	Status   string `json:"status"`
	//是否有扩展节点
	CanExpand bool `json:"canExpand"`
	//没有服务配置
	NoMetric bool `json:"noMetric"`
	//引导跳转url
	GuideJumpUrl string `json:"guideJumpUrl"`
	//跳转到paas监控页面url
	DetailJumpUrl string `json:"detailJumpUrl"`
	//基础面板属性
	Attrs []*NodeAttr `json:"attrs"`
	//弹窗展示的详情属性
	DetailAttrs []*NodeAttr `json:"detailAttrs"`
}

// FindAttr 遍历 DetailAttrs 数组，返回第一个满足条件的元素
func (n *NodeDetail) FindByAttr(predicate func(attr *NodeAttr) bool) *NodeAttr {
	for _, attr := range n.DetailAttrs {
		if attr != nil && predicate(attr) {
			return attr
		}
	}
	return nil
}

type NodeAttr struct {
	Key      string `json:"key"`
	Value    string `json:"value"`
	LabelKey string `json:"labelKey"`
	LabelVal string `json:"labelVal"`
	Status   string `json:"status"`
}

func NewNodeAttrWithLabel(key string, value string, labelKey string, labelVal string, status string) *NodeAttr {
	return &NodeAttr{
		Key:      key,
		Value:    value,
		Status:   status,
		LabelKey: labelKey,
		LabelVal: labelVal,
	}
}

func NewNodeAttr(key string, value string, status string) *NodeAttr {
	return &NodeAttr{
		Key:    key,
		Value:  value,
		Status: status,
	}
}

func NewNodeModel(nodeId string, nodeDetail NodeDetail) *NodeModel {
	return &NodeModel{
		NodeId: nodeId,
		Data:   nodeDetail,
	}
}

// 查询数据返回的json格式对象
type JsonObj struct {
	Results []struct {
		Columns []string `json:"columns"`
		Data    []struct {
			Row  []interface{} `json:"row"`
			Meta []interface{} `json:"meta"`
		} `json:"data"`
		LatencyInUs int    `json:"latencyInUs"`
		SpaceName   string `json:"spaceName"`
		PlanDesc    struct {
			PlanNodeDescs []struct {
				Name        string `json:"name"`
				ID          int    `json:"id"`
				OutputVar   string `json:"outputVar"`
				Description struct {
					Key string `json:"key"`
				} `json:"description"`
				Profiles []struct {
					Rows              int `json:"rows"`
					ExecDurationInUs  int `json:"execDurationInUs"`
					TotalDurationInUs int `json:"totalDurationInUs"`
					OtherStats        struct {
					} `json:"otherStats"`
				} `json:"profiles"`
				BranchInfo struct {
					IsDoBranch      bool `json:"isDoBranch"`
					ConditionNodeID int  `json:"conditionNodeId"`
				} `json:"branchInfo"`
				Dependencies []interface{} `json:"dependencies"`
			} `json:"planNodeDescs"`
			NodeIndexMap struct {
			} `json:"nodeIndexMap"`
			Format           string `json:"format"`
			OptimizeTimeInUs int    `json:"optimize_time_in_us"`
		} `json:"planDesc "`
		Comment string `json:"comment "`
	} `json:"results"`
	Errors []struct {
		Code    int    `json:"code"`
		Message string `json:"message"`
	} `json:"errors"`
}
