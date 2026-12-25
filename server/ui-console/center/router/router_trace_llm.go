package router

import (
	"net/http"
	"time"

	"github.com/ccfos/nightingale/v6/storage/es/llmstore"
	"github.com/gin-gonic/gin"
	"github.com/jaegertracing/jaeger/model"
	"github.com/toolkits/pkg/ginx"
	"github.com/toolkits/pkg/logger"
)

// llmConversationScope 会话检索与会话详情共用的必填范围，时间单位为毫秒。
type llmConversationScope struct {
	Namespace   string `json:"namespace"`
	ServiceName string `json:"service_name"`
	StartTime   int64  `json:"start_time"`
	EndTime     int64  `json:"end_time"`
}

func (p llmConversationScope) toScope() llmstore.Scope {
	scope := llmstore.Scope{Namespace: p.Namespace, ServiceName: p.ServiceName}
	if p.StartTime > 0 {
		scope.StartTime = time.UnixMilli(p.StartTime)
	}
	if p.EndTime > 0 {
		scope.EndTime = time.UnixMilli(p.EndTime)
	}
	return scope
}

// findConversationIdsParameters 会话检索请求。
type findConversationIdsParameters struct {
	llmConversationScope
	ConversationID string      `json:"conversation_id"`
	TraceID        string      `json:"trace_id"`
	AgentID        string      `json:"agent_id"`
	AgentName      string      `json:"agent_name"`
	UserID         string      `json:"user_id"`
	Input          string      `json:"input"`
	Tags           []TagValues `json:"tags"`
	Status         string      `json:"status"`       // all | success | error
	DurationGte    uint64      `json:"duration_gte"` // 毫秒
	DurationLte    uint64      `json:"duration_lte"` // 毫秒
	Order          string      `json:"order"`        // asc | desc，按会话 start_time
	Limit          int32       `json:"limit"`
	Cursor         string      `json:"cursor"`
}

type conversationIdsResponse struct {
	ConversationIds []string `json:"conversation_ids"`
	Cursor          string   `json:"cursor"`
	Truncated       bool     `json:"truncated"`
}

// listLLMConversationsParameters 会话详情请求。
type listLLMConversationsParameters struct {
	llmConversationScope
	ConversationIds []string `json:"conversation_ids"`
}

type llmConversationsResponse struct {
	Conversations []llmstore.Conversation `json:"conversations"`
	Cursor        string                  `json:"cursor"`
}

func llmBadRequest(c *gin.Context, err error) {
	c.JSON(http.StatusOK, gin.H{
		"code": 400,
		"msg":  "bad request: " + err.Error(),
	})
}

func llmServerError(c *gin.Context, err error) {
	c.JSON(http.StatusOK, gin.H{
		"code": -1,
		"msg":  err.Error(),
	})
}

func (rt Router) findConversationIds(c *gin.Context) {
	var p findConversationIdsParameters
	ginx.BindJSON(c, &p)

	cursor, err := llmstore.DecodeCursor(p.Cursor)
	if err != nil {
		llmBadRequest(c, err)
		return
	}
	traceID := ""
	if p.TraceID != "" {
		id, err := model.TraceIDFromString(p.TraceID)
		if err != nil {
			llmBadRequest(c, err)
			return
		}
		traceID = id.String()
	}
	tags := make([]llmstore.TagFilter, 0, len(p.Tags))
	for _, t := range p.Tags {
		tags = append(tags, llmstore.TagFilter{Name: t.Name, Values: t.Values})
	}

	query := &llmstore.ConversationQuery{
		Scope:          p.toScope(),
		ConversationID: p.ConversationID,
		TraceID:        traceID,
		AgentID:        p.AgentID,
		AgentName:      p.AgentName,
		UserID:         p.UserID,
		Input:          p.Input,
		Tags:           tags,
		Status:         llmstore.Status(p.Status),
		DurationMin:    time.Duration(p.DurationGte) * time.Millisecond,
		DurationMax:    time.Duration(p.DurationLte) * time.Millisecond,
		Order:          llmstore.Order(p.Order),
		Limit:          int(p.Limit),
		Cursor:         cursor,
	}
	if err := query.Normalize(); err != nil {
		llmBadRequest(c, err)
		return
	}

	page, err := llmstore.New(rt.Ctx.ObservableEsClient).FindConversationIDs(c.Request.Context(), query)
	if err != nil {
		logger.Errorf("find conversation ids failed: %v", err)
		llmServerError(c, err)
		return
	}

	resp := &conversationIdsResponse{
		ConversationIds: page.ConversationIDs,
		Truncated:       page.Truncated,
	}
	if resp.ConversationIds == nil {
		resp.ConversationIds = []string{}
	}
	if page.Next != nil {
		resp.Cursor = page.Next.Encode()
	}
	c.JSON(http.StatusOK, gin.H{
		"code": 0,
		"data": resp,
		"msg":  "success",
	})
}

func (rt Router) listLLMConversations(c *gin.Context) {
	var p listLLMConversationsParameters
	ginx.BindJSON(c, &p)

	scope := p.toScope()
	if err := scope.Validate(); err != nil {
		llmBadRequest(c, err)
		return
	}
	if len(p.ConversationIds) > llmstore.MaxLimit {
		llmBadRequest(c, llmstore.ErrTooManyIDs)
		return
	}
	empty := &llmConversationsResponse{Conversations: []llmstore.Conversation{}}
	if len(p.ConversationIds) == 0 {
		c.JSON(http.StatusOK, gin.H{"code": 0, "data": empty, "msg": "success"})
		return
	}

	ctx := c.Request.Context()
	convTraceIDs, err := llmstore.New(rt.Ctx.ObservableEsClient).FindConversationTraceIDs(ctx, scope, p.ConversationIds)
	if err != nil {
		logger.Errorf("find conversation traces failed: %v", err)
		llmServerError(c, err)
		return
	}

	seen := map[model.TraceID]struct{}{}
	traceIDs := make([]model.TraceID, 0)
	for _, item := range convTraceIDs {
		for _, raw := range item.TraceIDs {
			id, err := model.TraceIDFromString(raw)
			if err != nil {
				continue
			}
			if _, ok := seen[id]; !ok {
				seen[id] = struct{}{}
				traceIDs = append(traceIDs, id)
			}
		}
	}
	if len(traceIDs) == 0 {
		c.JSON(http.StatusOK, gin.H{"code": 0, "data": empty, "msg": "success"})
		return
	}

	traces, err := rt.TraceQueryService.FindTraceWithIds(ctx, traceIDs, scope.StartTime, scope.EndTime)
	if err != nil {
		logger.Errorf("load conversation traces failed: %v", err)
		llmServerError(c, err)
		return
	}

	c.JSON(http.StatusOK, gin.H{
		"code": 0,
		"data": &llmConversationsResponse{
			Conversations: llmstore.BuildConversations(p.ConversationIds, convTraceIDs, traces),
		},
		"msg": "success",
	})
}
