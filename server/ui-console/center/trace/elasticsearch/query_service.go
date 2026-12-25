package elasticsearch

import (
	"context"
	"encoding/json"
	"github.com/ccfos/nightingale/v6/pkg/es"
	"github.com/olivere/elastic"
	"github.com/toolkits/pkg/logger"
	"time"
)

type GetTagRequest struct {
	ServiceName string `json:"service_name"`
	StartTime   int64  `json:"start_time"`
	EndTime     int64  `json:"end_time"`
	Namespace   string `json:"namespace"`
	SpanKind    string `json:"span_kind"`
	TagKey      string `json:"tag_key"`
}

var ObservableEsClient *EsClient = nil
var _ QueryService = (*EsClient)(nil)

const JAEGER_SPAN_INDEX = "jaeger-span-read"

type EsClient struct {
	//可观测的es客户端
	esClient es.Client
}

// NewObservableEsClient 构建es搜索客户端
func NewObservableEsClient(client es.Client) {
	observableEsClient := &EsClient{
		esClient: client,
	}
	ObservableEsClient = observableEsClient
}

type QueryService interface {

	// ListRpcServiceName 罗列被调方法列表
	ListRpcServiceName(ctx context.Context, request GetTagRequest) ([]string, error)

	// ListTagKey 罗列tagKey的枚举值
	ListTagKey(ctx context.Context, request GetTagRequest) ([]string, error)

	// ListTagValues 罗列tagValue的枚举值
	ListTagValues(ctx context.Context, request GetTagRequest) ([]string, error)
}

// ListRpcServiceName 查询rpc方法集合
func (rt EsClient) ListRpcServiceName(ctx context.Context, request GetTagRequest) ([]string, error) {
	if len(request.ServiceName) == 0 {
		return []string{}, nil
	}
	searchResult, err := rt.esClient.
		Search(JAEGER_SPAN_INDEX).
		Query(buildListRpcSystemQuery(request)).
		Aggregation("group_by_service", buildListRpcSystemAgg()).
		Do(ctx)

	if err != nil {
		logger.Infof("get elastic search result err:%v", err)
		return nil, err
	}

	bucket, found := searchResult.Aggregations.Terms("group_by_service")
	if !found {
		logger.Infof("group_by_service bucket not found")
		return nil, nil
	}

	keyList := make([]string, len(bucket.Buckets))
	for _, bucket := range bucket.Buckets {
		operateName := bucket.Key.(string)
		keyList = append(keyList, operateName)
	}

	return keyList, nil
}

// 查询可观测 tag.key集合
func (rt EsClient) ListTagKey(ctx context.Context, request GetTagRequest) ([]string, error) {
	if len(request.ServiceName) == 0 {
		return []string{}, nil
	}
	searchResult, err := rt.esClient.
		Search(JAEGER_SPAN_INDEX).
		Query(buildTagKeyQuery(request)).
		Aggregation("nested_tags", buildListTagKeyAgg()).
		Do(ctx)

	jsonStr, err := json.Marshal(searchResult)
	logger.Infof("get elastic search result searchResult:%s", jsonStr)
	if err != nil {
		logger.Infof("get elastic search result err:%v", err)
		return nil, err
	}

	nestedBucket, found := searchResult.Aggregations.Nested("nested_tags")
	if !found {
		logger.Infof("nested_tags bucket not found")
		return nil, nil
	}
	groupByTagKeyBucket, found := nestedBucket.Aggregations.Terms("group_by_tag_key")
	if !found {
		logger.Infof("group_by_tag_key bucket not found")
		return nil, nil
	}
	keyList := make([]string, 0)
	for _, bucket := range groupByTagKeyBucket.Buckets {
		bucketKey := bucket.Key
		if bucketKey != nil && len(bucketKey.(string)) > 0 {
			keyList = append(keyList, bucketKey.(string))
		}
	}
	return keyList, nil
}

// 查询可观测 tag.value集合
func (rt EsClient) ListTagValues(ctx context.Context, request GetTagRequest) ([]string, error) {
	if len(request.ServiceName) == 0 || len(request.TagKey) == 0 {
		return []string{}, nil
	}
	searchResult, err := rt.esClient.
		Search(JAEGER_SPAN_INDEX).
		Query(buildTagValueQuery(request)).
		Aggregation("nested_tags", buildListTagValueAgg(request)).
		Do(ctx)

	if err != nil {
		logger.Infof("get elastic search result err:%v", err)
		return nil, err
	}

	nestedBucket, found := searchResult.Aggregations.Nested("nested_tags")
	if !found {
		logger.Infof("nested_tags bucket not found")
		return nil, nil
	}

	groupByTagValueSampleBucket, found := nestedBucket.Aggregations.Terms("group_by_tag_value_sample")
	if !found {
		logger.Infof("group_by_tag_key bucket not found")
		return nil, nil
	}

	filterTagValueBucket, found := groupByTagValueSampleBucket.Aggregations.Filter("filter_tag_value")
	if !found {
		logger.Infof("filter_tag_value_bucket not found")
		return nil, nil
	}

	groupByTagValueBucket, found := filterTagValueBucket.Aggregations.Terms("group_by_tag_value")
	if !found {
		logger.Infof("group_by_tag_value bucket not found")
		return nil, nil
	}
	var bucketKeys []string
	for _, bucket := range groupByTagValueBucket.Buckets {
		bucketKey := bucket.Key
		if bucketKey != nil && len(bucketKey.(string)) > 0 {
			bucketKeys = append(bucketKeys, bucketKey.(string))
		}
	}
	return bucketKeys, nil
}

// 可观测tag.value查询条件
func buildTagValueQuery(request GetTagRequest) elastic.Query {
	boolQuery := elastic.NewBoolQuery()
	//数据量过大，只统计最新1小时内的数据
	startTime := time.Now().Add(-1 * time.Hour).UnixMilli()
	//搜索最近1min内的数据，避免超时
	rangeQuery := elastic.NewRangeQuery("startTimeMillis").Gte(startTime)
	namespaceTagKeyQuery := elastic.NewTermsQuery("process.tags.key", "service.namespace")
	namespaceTagValueQuery := elastic.NewTermQuery("process.tags.value", request.Namespace)
	namespaceNestedQuery := elastic.NewNestedQuery("process.tags", elastic.NewBoolQuery().Must(namespaceTagKeyQuery).Must(namespaceTagValueQuery))
	serviceNameQuery := elastic.NewTermQuery("process.serviceName", request.ServiceName)

	tagsKeyQuery := elastic.NewTermsQuery("tags.key", request.TagKey)
	tagsKeyNestedQuery := elastic.NewNestedQuery("tags", elastic.NewBoolQuery().Must(tagsKeyQuery))
	boolQuery.Must(rangeQuery).Must(namespaceNestedQuery).Must(serviceNameQuery).Must(tagsKeyNestedQuery)
	return boolQuery
}

func buildTagKeyQuery(request GetTagRequest) elastic.Query {
	boolQuery := elastic.NewBoolQuery()
	//数据量过大，只统计最新1小时内的数据
	startTime := time.Now().Add(-1 * time.Hour).UnixMilli()
	//搜索最近1min内的数据，避免超时
	rangeQuery := elastic.NewRangeQuery("startTimeMillis").Gte(startTime)
	namespaceTagKeyQuery := elastic.NewTermsQuery("process.tags.key", "service.namespace")
	namespaceTagValueQuery := elastic.NewTermQuery("process.tags.value", request.Namespace)
	namespaceNestedQuery := elastic.NewNestedQuery("process.tags", elastic.NewBoolQuery().Must(namespaceTagKeyQuery).Must(namespaceTagValueQuery))
	serviceNameQuery := elastic.NewTermQuery("process.serviceName", request.ServiceName)
	boolQuery.Must(rangeQuery).Must(namespaceNestedQuery).Must(serviceNameQuery)
	return boolQuery
}

// 查询rpc.system列表
func buildListRpcSystemQuery(request GetTagRequest) elastic.Query {
	boolQuery := elastic.NewBoolQuery()
	endTime := time.Now().UnixMilli()
	startTime := endTime - 12*3600*1000 //避免对es造成大量数据扫描，提供12小时内采集数据的引导，不够则手动输入
	rangeQuery := elastic.NewRangeQuery("startTimeMillis").
		Gte(startTime).
		Lte(endTime)
	spanKindKeyQuery := elastic.NewTermQuery("tags.key", "span.kind")
	spanKindValueQuery := elastic.NewTermQuery("tags.value", request.SpanKind)
	spanKindNestedQuery := elastic.NewNestedQuery("tags", elastic.NewBoolQuery().Must(spanKindKeyQuery).Must(spanKindValueQuery))

	rpcTagKeyQuery := elastic.NewTermsQuery("tags.key", "rpc.system")
	rpcTagValueQuery := elastic.NewTermQuery("tags.value", "apache_dubbo")
	rpcNestedQuery := elastic.NewNestedQuery("tags", elastic.NewBoolQuery().Must(rpcTagKeyQuery).Must(rpcTagValueQuery))

	namespaceTagKeyQuery := elastic.NewTermsQuery("process.tags.key", "service.namespace")
	namespaceTagValueQuery := elastic.NewTermQuery("process.tags.value", request.Namespace)
	namespaceNestedQuery := elastic.NewNestedQuery("process.tags", elastic.NewBoolQuery().Must(namespaceTagKeyQuery).Must(namespaceTagValueQuery))
	serviceNameQuery := elastic.NewTermQuery("process.serviceName", request.ServiceName)

	boolQuery.Must(rangeQuery).Must(spanKindNestedQuery).Must(rpcNestedQuery).Must(serviceNameQuery).Must(namespaceNestedQuery)
	return boolQuery
}

// 可观测tag.value聚合条件
func buildListTagValueAgg(request GetTagRequest) elastic.Aggregation {
	return elastic.NewNestedAggregation().Path("tags").SubAggregation("group_by_tag_value_sample",
		elastic.
			NewSamplerAggregation().
			ShardSize(20000).
			SubAggregation("filter_tag_value", elastic.NewFilterAggregation().
				Filter(elastic.NewTermsQuery("tags.key", request.TagKey)).SubAggregation("group_by_tag_value",
				elastic.NewTermsAggregation().Field("tags.value").Size(20).ShowTermDocCountError(false).
					ExecutionHint("map").ShardSize(30))))
}

// 可观测tag.key聚合条件
func buildListTagKeyAgg() elastic.Query {
	return elastic.NewNestedAggregation().Path("tags").SubAggregation("group_by_tag_key", elastic.NewTermsAggregation().Field("tags.key").Size(100))
}

func buildListRpcSystemAgg() elastic.Aggregation {
	return elastic.NewTermsAggregation().Field("operationName").Size(200)
}
