package nebula

import (
	"encoding/json"
	"fmt"
	nebula_model "github.com/ccfos/nightingale/v6/models/nebula"
	"github.com/toolkits/pkg/logger"
	nebula "github.com/vesoft-inc/nebula-go/v3"
)

var log = nebula.DefaultLogger{}

type GraphClient struct {
	ConnectionPool *nebula.ConnectionPool
	NebulaConfig   NebulaConfig
}

type NebulaConfig struct {
	User     string
	Password string
	Address  string
	Port     int
	Space    string
}

var GraphClientModel *GraphClient = nil

func InitSessionPool(config NebulaConfig) {
	hostAddress := nebula.HostAddress{Host: config.Address, Port: config.Port}
	hostList := []nebula.HostAddress{hostAddress}
	defaultPoolConfig := nebula.GetDefaultConf()
	defaultPoolConfig.MaxConnPoolSize = 100
	defaultPoolConfig.UseHTTP2 = false

	pool, err := nebula.NewConnectionPool(hostList, defaultPoolConfig, log)
	if err != nil {
		log.Fatal(fmt.Sprintf("Fail to initialize the connection pool, hostList: %v, error: %s", hostList, err.Error()))
		return
	}
	GraphClientModel = new(GraphClient)
	GraphClientModel.ConnectionPool = pool
	GraphClientModel.NebulaConfig = config
}

func getDefaultSession() (*nebula.Session, error) {
	return getSession(GraphClientModel.NebulaConfig.User, GraphClientModel.NebulaConfig.Password)
}

func getSession(user, password string) (*nebula.Session, error) {
	session, err := GraphClientModel.ConnectionPool.GetSession(user, password)
	if err != nil {
		log.Fatal(fmt.Sprintf("Fail to create a new session from connection pool, username: %s, password: %s, %s",
			user, password, err.Error()))
	}
	return session, nil
}

func closeSession(session *nebula.Session) {
	if session != nil {
		session.Release()
	}
}

// 查询trace流量数据
func QueryTraceData(nodeName string, direction string, namespace string) nebula_model.JsonObj {
	var querySql string
	if direction == "up" {
		querySql = "match (a:service_node)<-[call]-(b:service_node) where a.service_node.namespace == \"" + namespace + "\" and a.service_node.name == \"" + nodeName + "\" return id(b),b.service_node.name,b.service_node.type,b.service_node.attrs,id(a),a.service_node.name,a.service_node.type,a.service_node.attrs,call.flow limit 100"
	} else {
		querySql = "match (a:service_node)-[call]->(b:service_node) where a.service_node.namespace == \"" + namespace + "\" and a.service_node.name == \"" + nodeName + "\" return id(a),a.service_node.name,a.service_node.type,a.service_node.attrs,id(b),b.service_node.name,b.service_node.type,b.service_node.attrs,call.flow limit 100"
	}
	return doExecuteQuery(querySql)
}

// 根据节点类型查询数据
func QueryByNodeType(nodeType string, namespace string) nebula_model.JsonObj {
	sql := "match (v1:service_node)-[e]->(v2:service_node) where v2.service_node.type=='%s' and v2.service_node.namespace=='%s' return v2"
	return doExecuteQuery(fmt.Sprintf(sql, nodeType, namespace))
}

// 根据服务名批量查询下游依赖组件类型
func QueryDependsByServiceName(namespace string) nebula_model.JsonObj {
	sql := "match (v1:service_node)-[e]->(v2:service_node) where v2.service_node.type in {'redis','mysql','elasticsearch'} and  v1.service_node.type=='java_application' " +
		"and v2.service_node.namespace=='%s' " +
		"return v2.service_node.name,v2.service_node.type,v1.service_node.name,v1.service_node.type"
	return doExecuteQuery(fmt.Sprintf(sql, namespace))
}

func QueryMySQLByServiceName(serviceName string, namespace string) nebula_model.JsonObj {
	sql := "match (v:service_node)-[e]->(v2:service_node) where v2.service_node.type=='mysql' " +
		"and v.service_node.name=='%s' " +
		"and v.service_node.namespace=='%s' " +
		"return v2.service_node.name,v2.service_node.attrs"
	return doExecuteQuery(fmt.Sprintf(sql, serviceName, namespace))
}

// 查询节点的上游依赖
func QueryUpDependsByNodeName(nodeNamesStr string) nebula_model.JsonObj {
	sql := "match (v1:service_node)-[e]->(v2:service_node) where " +
		"v2.service_node.name in %s return DISTINCT v2.service_node.name,v2.service_node.type,v1.service_node.name,v1.service_node.type"
	return doExecuteQuery(fmt.Sprintf(sql, nodeNamesStr))
}

// 查询节点上下游依赖个数
func CountServiceNodeDependsResult(nodeName string, direction string, namespace string) nebula_model.JsonObj {
	var querySql string
	if direction == "up" {
		querySql = "match (v1:service_node)-[e]->(v2:service_node) where v2.service_node.namespace ==\"" + namespace + "\" and v2.service_node.name==\"" + nodeName + "\" return COUNT(v1);\n"
	} else {
		querySql = "match (v1:service_node)-[e]->(v2:service_node) where v1.service_node.namespace ==\"" + namespace + "\" and v1.service_node.name==\"" + nodeName + "\" return COUNT(v2);\n"
	}
	return doExecuteQuery(querySql)
}

// 查询某个服务上下游依赖节点个数
func CountServiceNodeDepends(nodeName string, direction string, namespace string) int {
	countResult := CountServiceNodeDependsResult(nodeName, direction, namespace)
	if len(countResult.Results) > 0 && len(countResult.Results[0].Data) > 0 {
		nodeCountRow := countResult.Results[0].Data[0]
		return int(nodeCountRow.Row[0].(float64))
	}
	return 0
}

// 底层执行图数据库查询sql
func doExecuteQuery(sql string) nebula_model.JsonObj {
	session, _ := getDefaultSession()
	var jsonObj nebula_model.JsonObj
	session.Execute("use " + GraphClientModel.NebulaConfig.Space)
	jsonByteResult, err := session.ExecuteJson(sql)
	closeSession(session)
	if err != nil {
		logger.Errorf("fail to execute nebula sql query, %s", err.Error())
	} else {
		logger.Infof("success query sql %s,query result %s", sql, jsonObj)
	}
	json.Unmarshal(jsonByteResult, &jsonObj)
	return jsonObj
}
