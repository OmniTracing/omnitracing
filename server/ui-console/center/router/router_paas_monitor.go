package router

import (
	"encoding/json"
	"fmt"
	nebula_model "github.com/ccfos/nightingale/v6/models/nebula"
	prometheus_model "github.com/ccfos/nightingale/v6/models/prometheus"
	nebula "github.com/ccfos/nightingale/v6/storage/nebula"
	prometheus "github.com/ccfos/nightingale/v6/storage/prometheus"
	"github.com/gin-gonic/gin"
	"github.com/toolkits/pkg/ginx"
	"github.com/toolkits/pkg/logger"
	"math/rand"
	"sort"
	"strconv"
	"strings"
	"sync"
	"time"
)

const (
	CPU_RATE    = "cpu_rate"
	MEMORY_RATE = "memory_rate"
	CLIENT_QPS  = "client_qps"
	SERVER_QPS  = "server_qps"
	ALERT_COUNT = "alert_count"

	HEALTH  = "health"
	WARNING = "warning"

	JAVA_APPLICATION = "java_application"
	MYSQL            = "mysql"
	REDIS            = "redis"
	KAFKA            = "kafka"
	ELASTICSEARCH    = "elasticsearch"
	MONGODB          = "mongodb"

	//所有label前缀的常量均用于展示在页面上，请勿随意调整
	LABEL_CPU_USAGE                   = "CPU使用率"
	LABEL_MEM_USAGE                   = "内存使用率"
	LABEL_INSTANCE_COUNT              = "实例数"
	LABEL_ALERT_TIMES                 = "告警数"
	LABEL_KAFKA_TOPIC_PARTITION_COUNT = "分区数"
	LABEL_KAFKA_BROKER_IP             = "IP"
	LABEL_UP_NODE_COUNT               = "上游实例"
	LABEL_DOWN_NODE_COUNT             = "下游实例"

	LABEL_QPS                = "- QPS"
	LABEL_HTTP_SUCCESS_RATE  = "- HTTP_成功率"
	LABEL_RPC_SUCCESS_RATE   = "- RPC_成功率"
	LABEL_HTTP_TIME_COST_P90 = "- HTTP_耗时 (P90)"
	LABEL_HTTP_TIME_COST_P50 = "- HTTP_耗时 (P50)"

	LABEL_RPC_TIME_COST_P90 = "- RPC_耗时 (P90)"
	LABEL_RPC_TIME_COST_P50 = "- RPC_耗时 (P50)"

	// cmdb java_application

	LABEL_CMDB_TEAM_GROUP = "- 业务归组"
	LABEL_CMDB_DEVELOPER  = "- 负责人"

	// cmdb mysql
	LABEL_CMDB_MYSQL_TEAM_GROUP = "- 业务归组"
	LABEL_CMDB_MYSQL_REGION     = "- 地域"
	LABEL_CMDB_MYSQL_CPU        = "- CPU"
	LABEL_CMDB_MYSQL_MEMORY     = "- 内存"
	LABEL_CMDB_MYSQL_VOLUME     = "- 磁盘"

	// cmdb redis
	LABEL_CMDB_REDIS_TREM_GROUP = "- 业务归组"
	LABEL_CMDB_REDIS_REGION     = "- 地域"
	LABEL_CMDB_REDIS_VERSION    = "- 版本"
	LABEL_CMDB_REDIS_MEMORY     = "- 内存"

	LABEL_CMDB_MONGODB_VOLUME     = "- 磁盘空间"
	LABEL_CMDB_MONGODB_DISK_TYPE  = "- 磁盘类型"
	LABEL_CMDB_MONGODB_CPU        = "- CPU"
	LABEL_CMDB_MONGODB_MEM        = "- 内存"
	LABEL_CMDB_MONGODB_REGION     = "- 地域"
	LABEL_CMDB_MONGODB_TEAM_GROUP = "- 业务归组"

	// cmdb es
	LABEL_CMDB_ELASTICSEARCH_NODE_NUM  = "- 节点数"
	LABEL_CMDB_ELASTICSEARCH_CPU_NUM   = "- CPU核"
	LABEL_CMDB_ELASTICSEARCH_DISK_TYPE = "- 磁盘类型"
	LABEL_CMDB_ELASTICSEARCH_MEM_SIZE  = "- 内存"
	LABEL_CMDB_ELASTICSEARCH_REGION    = "- 地域"
	LABEL_CMDB_ELASTICSEARCH_VERSION   = "- 版本"

	LABEL_KEY_QPS                    = "qps"
	LABEL_KEY_HTTP_SUCCESS_RATE      = "http_success_rate"
	LABEL_KEY_RPC_SUCCESS_RATE       = "rpc_success_rate"
	LABEL_KEY_CPU_RATE               = "cpu_rate"
	LABEL_KEY_MEM_RATE               = "mem_rate"
	LABEL_KEY_RPC_REQUEST_TIME_COST  = "rpc_request_time_cost"
	LABEL_KEY_HTTP_REQUEST_TIME_COST = "http_request_time_cost"

	FUNC_MAX = "max"
	FUNC_MIN = "min"
	FUNC_AVG = "avg"
	P90      = "p90"
	P50      = "p50"

	LABEL_VOLUMN_USAGE       = "- 磁盘使用率"
	LABEL_CONNECTION_USAGE   = "- 连接利用率"
	LABEL_SLOW_QUERIES_COUNT = "- 慢查询数"
	LABEL_DB_SCHEMA          = "- 数据库"
	LABEL_REDIS_QPS          = "- QPS"
	LABEL_ES_INDEX_SPEED     = "- 写"
	LABEL_ES_SEARCH_SPEED    = "- 读"
	LABEL_DEFAULT_VALUE      = "-"
)

type ServiceTraceData struct {
	NodeList []*nebula_model.NodeModel `json:"nodeList"`
	EdgeList []*nebula_model.EdgeModel `json:"edgeList"`
}

type PaaSMetricRequest struct {
	Ip       string `json:"ip"`
	Port     string `json:"port"`
	PaasType string `json:"paasType"`
}

type ServiceNodeDetail struct {
	ServiceName       string
	AlertCount        string
	CpuRate           string
	MemRate           string
	ServerQPS         string
	ClientQPS         string
	ServiceType       string
	InstanceCount     int
	CpuStatus         string
	RedisCmdQps       string
	RedisCmdQpsStatus string
	MemStatus         string
	AlertStatus       string
	ServerQpsStatus   string
	ClientQpsStatus   string
}

type PaaSNodeInfo struct {
	NodeName       string `json:"nodeName"`
	NodeType       string `json:"nodeType"`
	NodeAttr       string `json:"nodeAttr"`
	CalledNodeName string `json:"calledNodeName"`
	CalledNodeType string `json:"calledNodeType"`
	CalledNodeAttr string `json:"calledNodeAttr"`
}

type PaaSNodeMetric struct {
	Code    string `json:"code"`
	Message string `json:"message"`
	Data    []struct {
		Start       string  `json:"start"`
		End         string  `json:"end"`
		Period      int     `json:"period"`
		Unit        string  `json:"unit"`
		MetricName  string  `json:"metricName"`
		MetricCname string  `json:"metricCname"`
		Value       float64 `json:"value"`
	} `json:"data"`
	TraceId string `json:"traceId"`
	Success bool   `json:"success"`
}

// 扩展查询参数
type ExtQueryParam struct {
	Num  int `form:"num"`
	Sort struct {
		SortBy   string `json:"sortBy"`
		SortType string `json:"sortType"`
	} `json:"sort"`
	NodeOption []*NodeOption `json:"nodeOption"`
}

type NodeOption struct {
	Label string `json:"label"`
	Func  string `json:"func"`
	Value int    `json:"value"`
}

type QueryMetricsParam struct {
	NodeName                string
	StartTime               string
	EndTime                 string
	Env                     string
	MetricsDataCollectorEnv string
	ExtQueryParamObj        *ExtQueryParam
}

//type TraceDataQueryOption struct {
//	//排序规则
//	SortOptions []*QueryOption `json:"sortOptions"`
//
//	//展示个数
//	NumOptions []*QueryOption `json:"numOptions"`
//
//	//计算属性
//	CountOption []*QueryOption `json:"countOption"`
//}
//
//type QueryOption struct {
//	Name     string `json:"name"`
//	Num      int    `json:"num"`
//	SortType string `json:"sortType"`
//	SortBy   string `json:"sortBy"`
//}

func (queryParam ExtQueryParam) FindLabel(labelKey string) *NodeOption {
	if queryParam.NodeOption == nil {
		return nil
	}
	for _, attr := range queryParam.NodeOption {
		if attr != nil && attr.Label == labelKey {
			return attr
		}
	}
	return nil
}

func (rt *Router) queryNodeByType(c *gin.Context) {
	nodeType := ginx.QueryStr(c, "nodeType")
	namespace := ginx.QueryStr(c, "namespace")
	jsonObj := nebula.QueryByNodeType(nodeType, namespace)
	var paasNodes []*PaaSNodeInfo
	if len(jsonObj.Results) == 0 {
		ginx.NewRender(c).Data(paasNodes, nil)
	}
	for i := 0; i < len(jsonObj.Results); i++ {
		for dataIndex := range jsonObj.Results[i].Data {
			nodeName := jsonObj.Results[i].Data[dataIndex].Row[0].(map[string]interface{})["service_node.name"].(string)
			nodeType := jsonObj.Results[i].Data[dataIndex].Row[0].(map[string]interface{})["service_node.type"].(string)
			paasNode := new(PaaSNodeInfo)
			paasNode.NodeName = nodeName
			paasNode.NodeType = nodeType
			paasNodes = append(paasNodes, paasNode)
		}
	}
	ginx.NewRender(c).Data(paasNodes, nil)
}

func (rt *Router) queryUpDependsByNodeName(c *gin.Context) {
	nodeNames := ginx.QueryStr(c, "nodeNames")
	nodeNamesStr, _ := buildNodeNamesString(nodeNames)
	jsonObj := nebula.QueryUpDependsByNodeName(nodeNamesStr)
	var paasNodes []*PaaSNodeInfo
	if len(jsonObj.Results) == 0 {
		ginx.NewRender(c).Data(paasNodes, nil)
		return
	}
	for i := 0; i < len(jsonObj.Results); i++ {
		for dataIndex := range jsonObj.Results[i].Data {
			calledNodeName := jsonObj.Results[i].Data[dataIndex].Row[0].(string)
			calledNodeType := jsonObj.Results[i].Data[dataIndex].Row[1].(string)
			nodeName := jsonObj.Results[i].Data[dataIndex].Row[2].(string)
			nodeType := jsonObj.Results[i].Data[dataIndex].Row[3].(string)
			paasNode := new(PaaSNodeInfo)
			paasNode.NodeName = nodeName
			paasNode.NodeType = nodeType
			paasNode.CalledNodeName = calledNodeName
			paasNode.CalledNodeType = calledNodeType
			paasNodes = append(paasNodes, paasNode)
		}
	}
	ginx.NewRender(c).Data(paasNodes, nil)
}

func (rt *Router) queryDependsByServiceName(c *gin.Context) {
	namespace := ginx.QueryStr(c, "namespace")
	jsonObj := nebula.QueryDependsByServiceName(namespace)
	var paasNodes []*PaaSNodeInfo
	if len(jsonObj.Results) == 0 {
		ginx.NewRender(c).Data(paasNodes, nil)
	}
	for i := 0; i < len(jsonObj.Results); i++ {
		for dataIndex := range jsonObj.Results[i].Data {
			calledNodeName := jsonObj.Results[i].Data[dataIndex].Row[0].(string)
			calledNodeType := jsonObj.Results[i].Data[dataIndex].Row[1].(string)
			nodeName := jsonObj.Results[i].Data[dataIndex].Row[2].(string)
			nodeType := jsonObj.Results[i].Data[dataIndex].Row[3].(string)
			paasNode := new(PaaSNodeInfo)
			paasNode.NodeName = nodeName
			paasNode.NodeType = nodeType
			paasNode.CalledNodeName = calledNodeName
			paasNode.CalledNodeType = calledNodeType
			paasNodes = append(paasNodes, paasNode)
		}
	}
	ginx.NewRender(c).Data(paasNodes, nil)
}

// CMDB removed per open-source architecture decision (D-08).

// 返回前端渲染界面会用到的配置
func (rt *Router) queryTraceDataOption(c *gin.Context) {
	respObj := new(map[string]interface{})
	queryOptionsJSONStr := rt.ApolloProperties.PaasQueryOptionConfig
	logger.Infof("json is :%s", queryOptionsJSONStr)
	_ = json.Unmarshal([]byte(queryOptionsJSONStr), &respObj)
	ginx.NewRender(c).Data(respObj, nil)
}

// 查询流量图数据
func (rt *Router) queryTraceData(c *gin.Context) {
	currentNodeId := ginx.QueryStr(c, "currentNodeId", "default_node_id")
	requestNodeName := ginx.QueryStr(c, "nodeName")
	namespace := ginx.QueryStr(c, "namespace")
	direction := ginx.QueryStr(c, "direction")
	//扩展参数
	extQueryParam := ginx.QueryStr(c, "extQueryParam", "{}")
	queryStartTime := ginx.QueryInt64(c, "startTime")
	queryEndTime := ginx.QueryInt64(c, "endTime")

	var extQueryParamObj *ExtQueryParam
	json.Unmarshal([]byte(extQueryParam), &extQueryParamObj)
	//logger.Infof("查询扩展信息参数:%s", extQueryParamObj)

	if extQueryParamObj.Num > 0 {
		//logger.Infof("num is:%s", extQueryParamObj.Num)
	}

	if extQueryParamObj.Sort.SortBy != "" && extQueryParamObj.Sort.SortType != "" {
		logger.Infof("sortBy is:%s,sortType is:%s", extQueryParamObj.Sort.SortBy, extQueryParamObj.Sort.SortType)
	}

	//最早查询时间点，需要控制prometheus的查询范围，避免长耗时sql
	earliestQueryTime := time.Now().Unix() - (1 * 3600)
	if queryStartTime < earliestQueryTime {
		queryStartTime = earliestQueryTime
	}
	startTime := strconv.FormatInt(queryStartTime, 10)
	endTime := strconv.FormatInt(queryEndTime, 10)

	nodeIconConfig := rt.ApolloProperties.PaasNodeIconConfig
	guideJumpUrl := rt.ApolloProperties.PaasMonitorGuideJumpUrl
	paasNodeDetailJumpUrl := rt.ApolloProperties.PaasNodeDetailJumpUrl
	metricsDataCollectorEnv := rt.ApolloProperties.MetricsDataCollectorEnv

	var nodeIconConfigMap map[string]interface{}
	_ = json.Unmarshal([]byte(nodeIconConfig), &nodeIconConfigMap)
	randomNum := rand.Intn(1000000)

	//从nebula查询拓扑关系
	jsonObj := nebula.QueryTraceData(requestNodeName, direction, namespace)
	var nodeList []*nebula_model.NodeModel
	var edgeList []*nebula_model.EdgeModel

	var wg sync.WaitGroup
	//var mu sync.Mutex

	// 创建任务通道
	taskCh := make(chan struct {
		ResultIndex int
		DataIndex   int
	}, len(jsonObj.Results))

	// 启动工作协程总数
	numWorkers := 30
	for i := 0; i < numWorkers; i++ {
		go func() {
			defer wg.Done()
			defer func() {
				if err := recover(); err != nil {
					logger.Errorf("goroutine node detail query err:%v", err)
				}
			}()
			for task := range taskCh {
				// 获取当前时间戳（毫秒级）
				begin := time.Now().UnixNano() / 1e6
				resultIndex := task.ResultIndex
				dataIndex := task.DataIndex
				data := jsonObj.Results[resultIndex].Data[dataIndex]

				// 发起调用节点
				nodeId := data.Row[0].(string)
				nodeName := data.Row[1].(string)
				nodeType := data.Row[2].(string)
				nodeAttrStr := data.Row[3].(string)
				if requestNodeName != nodeName {
					// 渲染的节点是新节点，则分配新的随机节点id
					nodeId = fmt.Sprintf("%s%d", nodeId, randomNum)
				} else {
					// 拓扑图的节点id使用之前的节点id
					nodeId = currentNodeId
				}
				nodeDetail := new(nebula_model.NodeDetail)
				nodeDetail.NodeType = nodeType
				nodeDetail.CanExpand = countNodeCanExpand(nodeName, direction, namespace)
				nodeDetail.Icon = getNodeIcon(nodeType, nodeIconConfigMap)
				nodeDetail.Attrs = buildNodeSimpleAttrs(nodeType, nodeName, startTime, endTime, namespace, metricsDataCollectorEnv, extQueryParamObj)
				nodeDetail.DetailAttrs = buildNodeDetailAttr(nodeType, nodeName, startTime, endTime, namespace, nodeAttrStr, metricsDataCollectorEnv, extQueryParamObj)
				nodeDetail.Status = buildStatusByAttr(nodeDetail.Attrs, nodeDetail.DetailAttrs)
				nodeDetail.NodeName = buildNodeName(nodeType, nodeName, nodeAttrStr)
				nodeDetail.NoMetric = !isNodeHasMetrics(nodeDetail.Attrs)
				if nodeDetail.NoMetric {
					nodeDetail.Attrs = nil
					nodeDetail.GuideJumpUrl = guideJumpUrl
				} else {
					nodeDetail.DetailJumpUrl = buildDetailJumpUrl(paasNodeDetailJumpUrl, nodeName, nodeType, namespace, requestNodeName)
				}

				nodeInfo := nebula_model.NewNodeModel(nodeId, *nodeDetail)
				// 被调用节点
				calledNodeId := data.Row[4].(string)
				calledNodeName := data.Row[5].(string)
				calledNodeType := data.Row[6].(string)
				calledNodeAttrStr := data.Row[7].(string)
				calledNodeDetail := new(nebula_model.NodeDetail)
				calledNodeDetail.NodeType = calledNodeType
				if requestNodeName != calledNodeName {
					// 渲染的节点是新节点，则分配新的随机节点id
					calledNodeId = fmt.Sprintf("%s%d", calledNodeId, randomNum)
				} else {
					// 拓扑图的节点id使用之前的节点id
					calledNodeId = currentNodeId
				}
				calledNodeDetail.Icon = getNodeIcon(calledNodeType, nodeIconConfigMap)
				calledNodeDetail.Attrs = buildNodeSimpleAttrs(calledNodeType, calledNodeName, startTime, endTime, namespace, metricsDataCollectorEnv, extQueryParamObj)
				calledNodeDetail.DetailAttrs = buildNodeDetailAttr(calledNodeType, calledNodeName, startTime, endTime, namespace, calledNodeAttrStr, metricsDataCollectorEnv, extQueryParamObj)
				calledNodeDetail.Status = buildStatusByAttr(calledNodeDetail.Attrs, calledNodeDetail.DetailAttrs)
				calledNodeDetail.NodeName = buildNodeName(calledNodeType, calledNodeName, calledNodeAttrStr)
				calledNodeDetail.CanExpand = countNodeCanExpand(calledNodeName, calledNodeId, namespace)
				calledNodeDetail.NoMetric = !isNodeHasMetrics(calledNodeDetail.Attrs)
				if calledNodeDetail.NoMetric {
					calledNodeDetail.GuideJumpUrl = guideJumpUrl
					calledNodeDetail.Attrs = nil
				} else {
					calledNodeDetail.DetailJumpUrl = buildDetailJumpUrl(paasNodeDetailJumpUrl, calledNodeName, calledNodeType, namespace, requestNodeName)
				}
				calledNodeInfo := nebula_model.NewNodeModel(calledNodeId, *calledNodeDetail)
				if !containsID(nodeList, nodeInfo.NodeId) {
					nodeList = append(nodeList, nodeInfo)
				}
				if !containsID(nodeList, calledNodeInfo.NodeId) {
					nodeList = append(nodeList, calledNodeInfo)
				}
				edgeList = append(edgeList, nebula_model.NewEdgeModel(nodeId, calledNodeId, ""))
				end := time.Now().UnixNano() / 1e6
				logger.Infof("单个链路的查询耗时:%d", end-begin)
			}
		}()
		wg.Add(1)
	}

	for i := 0; i < len(jsonObj.Results); i++ {
		for dataIndex := range jsonObj.Results[i].Data {
			taskCh <- struct {
				ResultIndex int
				DataIndex   int
			}{i, dataIndex}
		}
	}
	close(taskCh)
	// 等待所有任务完成
	wg.Wait()

	serviceTraceData := new(ServiceTraceData)
	serviceTraceData.EdgeList = edgeList
	serviceTraceData.NodeList = nodeList
	handleNodeGraphDisplay(serviceTraceData, extQueryParamObj, currentNodeId, direction)
	ginx.NewRender(c).Data(serviceTraceData, nil)
}

// 节点的最终展示渲染
func handleNodeGraphDisplay(serviceTraceData *ServiceTraceData, extQueryParamObj *ExtQueryParam, currentNodeId string, direction string) {
	if len(serviceTraceData.EdgeList) == 0 || len(serviceTraceData.NodeList) == 0 {
		return
	}
	if extQueryParamObj.Num == 0 {
		//如果没有选择数量，则默认最多展示100个节点
		extQueryParamObj.Num = 100
	}

	nodeList := serviceTraceData.NodeList
	edgeList := serviceTraceData.EdgeList
	sortType := extQueryParamObj.Sort.SortType
	sortBy := extQueryParamObj.Sort.SortBy

	// 筛选出属性命中和属性无命中的节点集合
	var filteredNodes []*nebula_model.NodeModel
	var noAttrNodes []*nebula_model.NodeModel
	for i := range nodeList {
		node := nodeList[i]
		currentAttr := node.Data.FindByAttr(func(attr *nebula_model.NodeAttr) bool {
			return attr.LabelKey == sortBy
		})
		if currentAttr != nil {
			filteredNodes = append(filteredNodes, node)
		} else {
			noAttrNodes = append(noAttrNodes, node)
		}
	}

	//属性命中的集合进行排序
	sort.Slice(filteredNodes, func(i, j int) bool {
		result := compareNodeAttr(filteredNodes[i].Data, filteredNodes[j].Data, sortType, sortBy)
		logger.Infof("compareNodeAttr result:%v", result)
		return result
	})
	sort.Slice(edgeList, func(i, j int) bool {
		return edgeList[i].Target < edgeList[j].Target
	})

	//有属性节点靠前 ，无属性节点靠后
	var allSortNodes []*nebula_model.NodeModel
	for i := range filteredNodes {
		node := filteredNodes[i]
		allSortNodes = append(allSortNodes, node)
	}
	for i := range noAttrNodes {
		node := noAttrNodes[i]
		allSortNodes = append(allSortNodes, node)
	}

	//被截取后的数组集合
	var subNodeList []*nebula_model.NodeModel
	var subEdgeList []*nebula_model.EdgeModel
	nodeLen := extQueryParamObj.Num
	count := 0
	//计算出截取后的节点数据
	for i := range allSortNodes {
		nodeModel := allSortNodes[i]
		if count >= nodeLen {
			break
		}
		//当前节点最后再放入
		if currentNodeId != nodeModel.NodeId {
			count++
			subNodeList = append(subNodeList, nodeModel)
		}
	}

	//需要补充当前节点数据，用于渲染数据使用
	for i := range allSortNodes {
		nodeModel := allSortNodes[i]
		if nodeModel.NodeId == currentNodeId {
			subNodeList = append(subNodeList, nodeModel)
		}
	}
	//logger.Infof("subNodeList:%s", subNodeList)
	for j := range subNodeList {
		nodeModel := subNodeList[j]
		for i := range edgeList {
			edgeModel := edgeList[i]
			if direction == "down" {
				if !containsEdgeID(subEdgeList, "", edgeModel.Target) && nodeModel.NodeId == edgeModel.Target {
					subEdgeList = append(subEdgeList, edgeModel)
					break
				}
			} else if direction == "up" {
				if !containsEdgeID(subEdgeList, edgeModel.Source, "") && nodeModel.NodeId == edgeModel.Source {
					subEdgeList = append(subEdgeList, edgeModel)
					break
				}
			}
		}
	}

	serviceTraceData.NodeList = subNodeList
	serviceTraceData.EdgeList = subEdgeList
}

func compareNodeAttr(currentNode nebula_model.NodeDetail, nextNode nebula_model.NodeDetail, sortType string, labelKey string) bool {
	//logger.Infof("compareNodeAttr: %s , nextNodeAttr: %s", currentNode, nextNode)
	if currentNode.DetailAttrs == nil || nextNode.DetailAttrs == nil {
		logger.Infof("empty attr param error")
		return false
	}

	currentNodeAttr := currentNode.FindByAttr(func(attr *nebula_model.NodeAttr) bool {
		return attr.LabelKey == labelKey
	})

	nextNodeAttr := nextNode.FindByAttr(func(attr *nebula_model.NodeAttr) bool {
		return attr.LabelKey == labelKey
	})

	if nextNodeAttr == nil || currentNodeAttr == nil {
		logger.Errorf("miss attr:%s", labelKey)
		return false
	}

	currentNodeLabelVal, _ := strconv.ParseFloat(currentNodeAttr.LabelVal, 64)
	nextNodeLabelVal, _ := strconv.ParseFloat(nextNodeAttr.LabelVal, 64)

	if sortType == "desc" {
		status := currentNodeLabelVal > nextNodeLabelVal
		logger.Infof("> %s,%s,%s", status, currentNodeLabelVal, nextNodeLabelVal)
		return status
	} else {
		status := currentNodeLabelVal < nextNodeLabelVal
		logger.Infof("< %s,%s,%s", status, currentNodeLabelVal, nextNodeLabelVal)
		return status
	}
}

func buildDetailJumpUrl(paasNodeDetailJumpUrl string, nodeName string, nodeType string, namespace string, serviceName string) string {
	if nodeType == REDIS || nodeType == MYSQL || nodeType == ELASTICSEARCH {
		addr := strings.Split(nodeName, ":")
		return fmt.Sprintf("%s?ip=%s&port=%s&nodeType=%s&namespace=%s&serviceName=%s", paasNodeDetailJumpUrl, addr[0], addr[1], nodeType, namespace, serviceName)
	}
	return ""
}

func buildNodeName(nodeType string, nodeName string, nodeAttrStr string) string {
	if nodeType == REDIS {
		return "[redis] " + nodeName
	} else if nodeType == ELASTICSEARCH {
		return "[elasticsearch] " + nodeName
	} else if nodeType == MYSQL || nodeType == MONGODB {
		schemaName := getFieldFromJsonStr(nodeAttrStr, "db.name")
		return nodeName + "/" + schemaName
	}
	return nodeName
}

func isNodeHasMetrics(simpleAttr []*nebula_model.NodeAttr) bool {
	if len(simpleAttr) == 0 {
		return false
	}
	for i := 0; i < len(simpleAttr); i++ {
		if simpleAttr[i].Value != "" && simpleAttr[i].Value != LABEL_DEFAULT_VALUE {
			return true
		}
	}
	return false
}

func buildStatusByAttr(simpleAttr []*nebula_model.NodeAttr, detailAttrs []*nebula_model.NodeAttr) string {
	if !isNodeHasMetrics(simpleAttr) {
		return WARNING
	}
	for _, attr := range simpleAttr {
		if attr.Status == WARNING {
			return WARNING
		}
	}
	for _, attr := range detailAttrs {
		if attr.Status == WARNING {
			return WARNING
		}
	}
	return HEALTH
}

func buildNodeDetailAttr(nodeType string, nodeName string, startTime string, endTime string, namespace string, nodeAttr string, metricsDataCollectorEnv string, extQueryParamObj *ExtQueryParam) []*nebula_model.NodeAttr {
	var nodeAttrs []*nebula_model.NodeAttr
	reqParam := &prometheus.PrometheusReqParam{ServiceName: nodeName, StartTime: startTime, EndTime: endTime, Namespace: namespace, MetricNamespace: metricsDataCollectorEnv}

	upNodeCount := nebula.CountServiceNodeDepends(nodeName, "up", namespace)
	nodeAttrs = append(nodeAttrs, nebula_model.NewNodeAttr(LABEL_UP_NODE_COUNT, fmt.Sprintf("%d%s", upNodeCount, "个"), ""))
	downNodeCount := nebula.CountServiceNodeDepends(nodeName, "down", namespace)
	nodeAttrs = append(nodeAttrs, nebula_model.NewNodeAttr(LABEL_DOWN_NODE_COUNT, fmt.Sprintf("%d%s", downNodeCount, "个"), ""))

	if nodeType == JAVA_APPLICATION {
		serverQpsResult := prometheus.QueryServerQps(*reqParam)
		serverQpsAttr := nebula_model.NewNodeAttrWithLabel(LABEL_QPS, "", LABEL_KEY_QPS, "", "")
		if serverQpsResult != nil {
			serverQpsAttr.LabelVal = serverQpsResult.Value
			serverQpsAttr.Value = formatQPSUnit(serverQpsResult.Value)
			nodeAttrs = append(nodeAttrs, serverQpsAttr)
		}

		hasHttpRequestedRecord := prometheus.HasHttpRequestedRecord(*reqParam)
		if hasHttpRequestedRecord {
			httpRequestedSuccessRateResult := prometheus.QueryHttpRequestedSuccessRate(*reqParam)
			if httpRequestedSuccessRateResult != nil {
				status := HEALTH
				if isLowerThan(httpRequestedSuccessRateResult.Value, 80) {
					status = WARNING
				}
				nodeAttrs = append(nodeAttrs, nebula_model.NewNodeAttrWithLabel(LABEL_HTTP_SUCCESS_RATE, formatFloatValueInRate(httpRequestedSuccessRateResult.Value)+"%", LABEL_KEY_HTTP_SUCCESS_RATE, httpRequestedSuccessRateResult.Value, status))
			}

			nodeOption := extQueryParamObj.FindLabel(LABEL_KEY_HTTP_REQUEST_TIME_COST)
			httpRtResult := new(prometheus_model.ServiceNodeMetrics)
			if nodeOption != nil && P50 == nodeOption.Func {
				httpRtResult = prometheus.QueryP50HttpRt(*reqParam)
				if httpRtResult != nil {
					nodeAttrs = append(nodeAttrs, nebula_model.NewNodeAttrWithLabel(LABEL_HTTP_TIME_COST_P50, formatFloatValueInRate(httpRtResult.Value)+"ms", LABEL_KEY_HTTP_REQUEST_TIME_COST, httpRtResult.Value, ""))
				}
			} else {
				httpRtResult = prometheus.QueryP90HttpRt(*reqParam)
				if httpRtResult != nil {
					nodeAttrs = append(nodeAttrs, nebula_model.NewNodeAttrWithLabel(LABEL_HTTP_TIME_COST_P90, formatFloatValueInRate(httpRtResult.Value)+"ms", LABEL_KEY_HTTP_REQUEST_TIME_COST, httpRtResult.Value, ""))
				}
			}
		}

		hasDubboRequestedRecord := prometheus.HasDubboRequestedRecord(*reqParam)
		if hasDubboRequestedRecord {
			dubboRequestedSuccessRateResult := prometheus.QueryDubboRequestedSuccessRate(*reqParam)
			if dubboRequestedSuccessRateResult != nil {
				status := HEALTH
				if isLowerThan(dubboRequestedSuccessRateResult.Value, 0.8) {
					status = WARNING
				}
				nodeAttrs = append(nodeAttrs, nebula_model.NewNodeAttrWithLabel(LABEL_RPC_SUCCESS_RATE, adjustNumber100TimesToOneDecimal(dubboRequestedSuccessRateResult.Value), LABEL_KEY_RPC_SUCCESS_RATE, dubboRequestedSuccessRateResult.Value, status))
			}

			nodeOption := extQueryParamObj.FindLabel(LABEL_KEY_RPC_REQUEST_TIME_COST)
			httpRtResult := new(prometheus_model.ServiceNodeMetrics)
			if nodeOption != nil && P50 == nodeOption.Func {
				httpRtResult = prometheus.QueryP50DubboRt(*reqParam)
				if httpRtResult != nil {
					nodeAttrs = append(nodeAttrs, nebula_model.NewNodeAttrWithLabel(LABEL_RPC_TIME_COST_P50, formatFloatValueInRate(httpRtResult.Value)+"ms", LABEL_KEY_RPC_REQUEST_TIME_COST, httpRtResult.Value, ""))
				}
			} else {
				httpRtResult = prometheus.QueryP90DubboRt(*reqParam)
				if httpRtResult != nil {
					nodeAttrs = append(nodeAttrs, nebula_model.NewNodeAttrWithLabel(LABEL_RPC_TIME_COST_P90, formatFloatValueInRate(httpRtResult.Value)+"ms", LABEL_KEY_RPC_REQUEST_TIME_COST, httpRtResult.Value, ""))
				}
			}
		}
	} else if nodeType == MYSQL {
		schemaName := getFieldFromJsonStr(nodeAttr, "db.name")
		schemaNameAttr := new(nebula_model.NodeAttr)
		schemaNameAttr.Key = LABEL_DB_SCHEMA
		schemaNameAttr.Value = schemaName
		nodeAttrs = append(nodeAttrs, schemaNameAttr)

		addressArr := strings.Split(nodeName, ":")
		ip := addressArr[0]
		reqParam.CdbIp = ip
		cdbVolumeRateMetrics := prometheus.QueryCDBVolumeRate(*reqParam)
		if cdbVolumeRateMetrics != nil {
			cdbVolumeRate := new(nebula_model.NodeAttr)
			cdbVolumeRate.Key = LABEL_VOLUMN_USAGE
			cdbVolumeRate.Value = adjustNumberToOneDecimal(cdbVolumeRateMetrics.Value)
			nodeAttrs = append(nodeAttrs, cdbVolumeRate)
		}

		//当前打开连接数/最大连接数
		connectionUsageMetrics := prometheus.QueryCDBConnectionUseRate(*reqParam)
		if connectionUsageMetrics != nil {
			connectionRate := new(nebula_model.NodeAttr)
			connectionRate.Key = LABEL_CONNECTION_USAGE
			connectionRate.Value = adjustNumberToOneDecimal(connectionUsageMetrics.Value)
			if isGreaterThan(connectionRate.Value, 80) {
				connectionRate.Status = WARNING
			}
			nodeAttrs = append(nodeAttrs, connectionRate)
		}

		slowQueriesMetrics := prometheus.QueryCDBSlowQueries(*reqParam)
		if slowQueriesMetrics != nil {
			nodeAttrs = append(nodeAttrs, nebula_model.NewNodeAttr(LABEL_SLOW_QUERIES_COUNT, slowQueriesMetrics.Value, ""))
		}
	} else if nodeType == MONGODB {
		schemaName := getFieldFromJsonStr(nodeAttr, "db.name")
		nodeAttrs = append(nodeAttrs, nebula_model.NewNodeAttr(LABEL_DB_SCHEMA, schemaName, ""))
	} else if nodeType == REDIS {
		addressArr := strings.Split(nodeName, ":")
		reqParam.RedisIp = addressArr[0]
		cmdSpeedMetrics := prometheus.QueryRedisCmdSpeed(*reqParam)
		if cmdSpeedMetrics != nil {
			nodeAttrs = append(nodeAttrs, nebula_model.NewNodeAttr(LABEL_REDIS_QPS, formatQPSUnit(cmdSpeedMetrics.Value), ""))
		}
		slowQueriesAttr := prometheus.QueryRedisSlowQueries(*reqParam)
		if slowQueriesAttr != nil {
			nodeAttrs = append(nodeAttrs, nebula_model.NewNodeAttr(LABEL_SLOW_QUERIES_COUNT, slowQueriesAttr.Value, ""))
		}
	} else if nodeType == ELASTICSEARCH {
		addressArr := strings.Split(nodeName, ":")
		reqParam.ElasticSearchIp = addressArr[0]
		indexSpeedMetrics := prometheus.QueryElasticSearchIndexSpeed(*reqParam)
		if indexSpeedMetrics != nil {
			nodeAttrs = append(nodeAttrs, nebula_model.NewNodeAttr(LABEL_ES_INDEX_SPEED, formatQPSUnit(indexSpeedMetrics.Value), ""))
		}
		searchSpeedMetrics := prometheus.QueryElasticSearchSearchSpeed(*reqParam)
		if searchSpeedMetrics != nil {
			nodeAttrs = append(nodeAttrs, nebula_model.NewNodeAttr(LABEL_ES_SEARCH_SPEED, formatQPSUnit(searchSpeedMetrics.Value), ""))
		}
	}
	return nodeAttrs
}

// 计算节点是否可以扩展开来
func countNodeCanExpand(nodeName string, direction string, namespace string) bool {
	countResult := nebula.CountServiceNodeDepends(nodeName, direction, namespace)
	return countResult > 0
}

// 构建节点属性
func buildNodeSimpleAttrs(nodeType string, nodeName string, startTime string, endTime string, namespace string, metricsDataCollectorEnv string, extQueryParamObj *ExtQueryParam) []*nebula_model.NodeAttr {
	var nodeAttrs []*nebula_model.NodeAttr
	reqParam := &QueryMetricsParam{ExtQueryParamObj: extQueryParamObj, NodeName: nodeName, StartTime: startTime, EndTime: endTime, Env: namespace, MetricsDataCollectorEnv: metricsDataCollectorEnv}
	if nodeType == JAVA_APPLICATION {
		nodeDetail := queryJavaApplicationDetail(*reqParam)
		nodeAttrs = append(nodeAttrs, nebula_model.NewNodeAttr(LABEL_CPU_USAGE, nodeDetail.CpuRate, nodeDetail.CpuStatus))
		nodeAttrs = append(nodeAttrs, nebula_model.NewNodeAttr(LABEL_INSTANCE_COUNT, formatRateValueInRate(strconv.Itoa(nodeDetail.InstanceCount), "0"), ""))
		nodeAttrs = append(nodeAttrs, nebula_model.NewNodeAttr(LABEL_MEM_USAGE, nodeDetail.MemRate, nodeDetail.MemStatus))
		nodeAttrs = append(nodeAttrs, nebula_model.NewNodeAttr(LABEL_ALERT_TIMES, nodeDetail.AlertCount, nodeDetail.AlertStatus))
	} else if nodeType == MYSQL {
		nodeDetail := queryMySQLDetail(*reqParam)
		nodeAttrs = append(nodeAttrs, nebula_model.NewNodeAttr(LABEL_CPU_USAGE, nodeDetail.CpuRate, nodeDetail.CpuStatus))
		nodeAttrs = append(nodeAttrs, nebula_model.NewNodeAttr(LABEL_MEM_USAGE, nodeDetail.MemRate, nodeDetail.MemStatus))
	} else if nodeType == REDIS {
		nodeDetail := queryRedisDetail(*reqParam)
		nodeAttrs = append(nodeAttrs, nebula_model.NewNodeAttr(LABEL_CPU_USAGE, nodeDetail.CpuRate, nodeDetail.CpuStatus))
		nodeAttrs = append(nodeAttrs, nebula_model.NewNodeAttr(LABEL_MEM_USAGE, nodeDetail.MemRate, nodeDetail.MemStatus))
	} else if nodeType == ELASTICSEARCH {
		nodeDetail := queryElasticsearchDetail(*reqParam)
		nodeAttrs = append(nodeAttrs, nebula_model.NewNodeAttr(LABEL_CPU_USAGE, nodeDetail.CpuRate, nodeDetail.CpuStatus))
		nodeAttrs = append(nodeAttrs, nebula_model.NewNodeAttr(LABEL_MEM_USAGE, nodeDetail.MemRate, nodeDetail.MemStatus))
	} else if nodeType == KAFKA {
		//todo 暂时无数据可查
		nodeAttrs = append(nodeAttrs, nebula_model.NewNodeAttr(LABEL_KAFKA_TOPIC_PARTITION_COUNT, LABEL_DEFAULT_VALUE, ""))
		nodeAttrs = append(nodeAttrs, nebula_model.NewNodeAttr(LABEL_KAFKA_BROKER_IP, LABEL_DEFAULT_VALUE, ""))
	}
	return nodeAttrs
}

// 查询mysql指标
func queryMySQLDetail(param QueryMetricsParam) *ServiceNodeDetail {
	addressArr := strings.Split(param.NodeName, ":")
	serviceNodeDetail := new(ServiceNodeDetail)
	serviceNodeDetail.ServiceName = param.NodeName
	serviceNodeDetail.ServiceType = MYSQL

	reqParam := &prometheus.PrometheusReqParam{CdbIp: addressArr[0], MetricNamespace: param.MetricsDataCollectorEnv, StartTime: param.StartTime, EndTime: param.EndTime}
	cdbCpuMetrics := prometheus.QueryCDBCpuUseRate(*reqParam)
	if cdbCpuMetrics != nil {
		serviceNodeDetail.CpuRate = adjustNumberToOneDecimal(cdbCpuMetrics.Value)
		serviceNodeDetail.CpuStatus = buildServiceStatus(adjustNumberDivisionBy100(cdbCpuMetrics.Value), CPU_RATE)
	}

	cdbMemoryMetrics := prometheus.QueryCDBMemoryUseRate(*reqParam)
	if cdbMemoryMetrics != nil {
		serviceNodeDetail.MemRate = adjustNumberToOneDecimal(cdbMemoryMetrics.Value)
		serviceNodeDetail.MemStatus = buildServiceStatus(adjustNumberDivisionBy100(cdbMemoryMetrics.Value), MEMORY_RATE)
	}
	return serviceNodeDetail
}

// 查询redis节点详情信息
func queryRedisDetail(param QueryMetricsParam) *ServiceNodeDetail {
	addressArr := strings.Split(param.NodeName, ":")
	reqParam := &prometheus.PrometheusReqParam{RedisIp: addressArr[0], MetricNamespace: param.MetricsDataCollectorEnv, StartTime: param.StartTime, EndTime: param.EndTime}
	redisUseRateMetrics := prometheus.QueryRedisCpuUseRate(*reqParam)
	serviceNodeDetail := new(ServiceNodeDetail)
	if redisUseRateMetrics != nil {
		serviceNodeDetail.CpuRate = adjustNumberToOneDecimal(redisUseRateMetrics.Value)
		serviceNodeDetail.CpuStatus = buildServiceStatus(adjustNumberDivisionBy100(redisUseRateMetrics.Value), CPU_RATE)
	} else {
		serviceNodeDetail.CpuRate = LABEL_DEFAULT_VALUE
	}
	redisMemMetrics := prometheus.QueryRedisMemUseRate(*reqParam)
	if redisMemMetrics != nil {
		serviceNodeDetail.MemRate = adjustNumberToOneDecimal(redisMemMetrics.Value)
		serviceNodeDetail.MemStatus = buildServiceStatus(adjustNumberDivisionBy100(redisMemMetrics.Value), MEMORY_RATE)
	} else {
		serviceNodeDetail.MemRate = LABEL_DEFAULT_VALUE
	}
	return serviceNodeDetail
}

// 查询es节点详情信息
func queryElasticsearchDetail(param QueryMetricsParam) *ServiceNodeDetail {
	address := strings.Split(param.NodeName, ":")
	reqParam := &prometheus.PrometheusReqParam{ServiceName: param.NodeName, ElasticSearchIp: address[0], MetricNamespace: param.MetricsDataCollectorEnv, StartTime: param.StartTime, EndTime: param.EndTime}
	memMetrics := prometheus.QueryElasticSearchMemUsageAvg(*reqParam)
	serviceNodeDetail := new(ServiceNodeDetail)
	if memMetrics != nil {
		serviceNodeDetail.MemRate = adjustNumberToOneDecimal(memMetrics.Value)
		serviceNodeDetail.MemStatus = buildServiceStatus(adjustNumberDivisionBy100(memMetrics.Value), MEMORY_RATE)
	} else {
		serviceNodeDetail.MemRate = LABEL_DEFAULT_VALUE
	}
	cpuMetrics := prometheus.QueryElasticSearchCpuUsageAvg(*reqParam)
	if cpuMetrics != nil {
		serviceNodeDetail.CpuRate = adjustNumberToOneDecimal(cpuMetrics.Value)
		serviceNodeDetail.CpuStatus = buildServiceStatus(adjustNumberDivisionBy100(cpuMetrics.Value), CPU_RATE)
	} else {
		serviceNodeDetail.CpuRate = LABEL_DEFAULT_VALUE
	}
	return serviceNodeDetail
}

// 查询Java服务详情信息
func queryJavaApplicationDetail(param QueryMetricsParam) *ServiceNodeDetail {
	reqParam := &prometheus.PrometheusReqParam{ServiceName: param.NodeName, StartTime: param.StartTime, EndTime: param.EndTime, Namespace: param.Env}
	alertCountMetrics := prometheus.QueryAlertCount(*reqParam)

	queryParamObj := param.ExtQueryParamObj

	//cpu统计
	cpuRateMetrics := new(prometheus_model.ServiceNodeMetrics)
	nodeOption := queryParamObj.FindLabel(LABEL_KEY_CPU_RATE)
	if nodeOption != nil {
		if FUNC_AVG == nodeOption.Func {
			cpuRateMetrics = prometheus.QueryServiceAvgCpuRate(*reqParam)
		} else if FUNC_MIN == nodeOption.Func {
			cpuRateMetrics = prometheus.QueryServiceMinCpuRate(*reqParam)
		} else {
			cpuRateMetrics = prometheus.QueryServiceMaxCpuRate(*reqParam)
		}
	}
	instanceMetrics := prometheus.QueryInstanceInfo(*reqParam)
	serviceNodeDetail := new(ServiceNodeDetail)
	if alertCountMetrics != nil {
		serviceNodeDetail.AlertCount = alertCountMetrics.Value
		serviceNodeDetail.AlertStatus = buildServiceStatus(alertCountMetrics.Value, ALERT_COUNT)
	}
	if cpuRateMetrics != nil {
		serviceNodeDetail.CpuRate = adjustNumber100TimesToOneDecimal(cpuRateMetrics.Value)
		serviceNodeDetail.CpuStatus = buildServiceStatus(cpuRateMetrics.Value, CPU_RATE)
	}

	//统计实例ip，查询内存负载
	serviceNodeDetail.InstanceCount = len(instanceMetrics)
	if serviceNodeDetail.InstanceCount > 0 {
		instanceIpList := []string{}
		for index := range instanceMetrics {
			instanceIpList = append(instanceIpList, instanceMetrics[index].Instance)
		}
		reqParam.InstanceIds = strings.Join(instanceIpList, "|")
		memoryRate := new(prometheus_model.ServiceNodeMetrics)

		nodeOption := queryParamObj.FindLabel(LABEL_KEY_MEM_RATE)
		if nodeOption != nil {
			if FUNC_AVG == nodeOption.Func {
				memoryRate = prometheus.QueryServiceAvgMemoryRate(*reqParam)
			} else if FUNC_MIN == nodeOption.Func {
				memoryRate = prometheus.QueryServiceMinMemoryRate(*reqParam)
			} else {
				memoryRate = prometheus.QueryServiceMaxMemoryRate(*reqParam)
			}
		}
		if memoryRate != nil {
			serviceNodeDetail.MemRate = adjustNumber100TimesToOneDecimal(memoryRate.Value)
			serviceNodeDetail.MemStatus = buildServiceStatus(memoryRate.Value, MEMORY_RATE)
		}
	}
	return serviceNodeDetail
}

func getFieldFromJsonStr(jsonStr string, fieldName string) string {
	if jsonStr == "" {
		return ""
	}
	var data map[string]interface{}
	err := json.Unmarshal([]byte(jsonStr), &data)
	if err != nil {
		logger.Errorf("json 解析异常")
		return "unknown-db"
	}
	// 解析 "name" 字段
	if expectVal, ok := data[fieldName].(string); ok {
		return expectVal
	}
	return ""
}

// 根据配置读取paas节点图标
func getNodeIcon(nodeType string, nodeIconConfigMap map[string]interface{}) string {
	iconUrl, exists := nodeIconConfigMap[nodeType]
	if exists {
		return iconUrl.(string)
	}
	return ""
}

// 检查节点ID是否存在的辅助函数
func containsID(nodeList []*nebula_model.NodeModel, id string) bool {
	for _, node := range nodeList {
		if node.NodeId == id {
			return true
		}
	}
	return false
}

func containsEdgeID(edgeList []*nebula_model.EdgeModel, sourceId string, targetId string) bool {
	for _, edge := range edgeList {
		if edge.Source == sourceId {
			return true
		} else if edge.Target == targetId {
			return true
		}
	}
	return false
}

// float数值保留小数点后1位
func formatFloatValueInRate(floatStr string) string {
	qpsNumber, _ := strconv.ParseFloat(floatStr, 64)
	return strconv.FormatFloat(qpsNumber, 'f', 0, 64)
}

func formatQPSUnit(floatStr string) string {
	qpsNumber, _ := strconv.ParseFloat(floatStr, 64)
	return strconv.FormatFloat(qpsNumber, 'f', 0, 64) + "次/秒"
}

func isLowerThan(value string, limit float64) bool {
	floatVal, _ := strconv.ParseFloat(value, 64)
	return floatVal < limit
}

func isGreaterThan(value string, limit float64) bool {
	floatVal, _ := strconv.ParseFloat(value, 64)
	return floatVal > limit
}

func formatRateValueInRate(value string, defaultVal string) string {
	if value == "" {
		return defaultVal
	}
	return value
}

func adjustNumberToOneDecimal(value string) string {
	if value == "" {
		return LABEL_DEFAULT_VALUE
	}
	rateNumber, _ := strconv.ParseFloat(value, 64)
	rateStr := strconv.FormatFloat(rateNumber, 'f', 0, 64) + "%"
	return rateStr
}

func adjustNumber100TimesToOneDecimal(value string) string {
	number, _ := strconv.ParseFloat(value, 64)
	return strconv.FormatFloat(number*100, 'f', 0, 64) + "%"
}

func adjustNumberDivisionBy100(value string) string {
	number, _ := strconv.ParseFloat(value, 64)
	return strconv.FormatFloat(number/100, 'f', 2, 64)
}

func buildServiceStatus(rate string, metricsType string) string {
	rateNumber, _ := strconv.ParseFloat(rate, 64)
	if MEMORY_RATE == metricsType {
		if rateNumber > 0.95 {
			return WARNING
		}
		return HEALTH
	} else if CPU_RATE == metricsType {
		if rateNumber > 0.8 {
			return WARNING
		}
		return HEALTH
	} else if ALERT_COUNT == metricsType {
		if rateNumber > 50 {
			return WARNING
		}
		return HEALTH
	}
	return HEALTH
}

func buildNodeNamesString(input string) (string, error) {
	input = strings.TrimSpace(input)
	items := strings.Split(input, ",")
	var resultItems []string
	for _, item := range items {
		trimmed := strings.TrimSpace(item)
		if trimmed != "" {
			resultItems = append(resultItems, fmt.Sprintf("'%s'", trimmed))
		}
	}
	return "{" + strings.Join(resultItems, ",") + "}", nil
}
