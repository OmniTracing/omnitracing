package ctx

import (
	"context"
	"github.com/reugn/go-quartz/quartz"

	"github.com/ccfos/nightingale/v6/pkg/observe"

	"github.com/ccfos/nightingale/v6/conf"
	"github.com/ccfos/nightingale/v6/pkg/es"

	"gorm.io/gorm"
)

type Context struct {
	DB                     *gorm.DB
	CenterApi              conf.CenterApi
	Ctx                    context.Context
	IsCenter               bool
	ApolloProperties       conf.ApolloProperties
	EsClient               es.Client
	ObservableEsClient     es.Client
	ObservDataServerClient *observe.ObservDataServerClient
	SamplingScheduler      quartz.Scheduler
}

func NewContext(ctx context.Context, db *gorm.DB, isCenter bool, centerApis ...conf.CenterApi) *Context {
	var api conf.CenterApi
	if len(centerApis) > 0 {
		api = centerApis[0]
	}

	return &Context{
		Ctx:       ctx,
		DB:        db,
		CenterApi: api,
		IsCenter:  isCenter,
	}
}

// set db to Context
func (c *Context) SetDB(db *gorm.DB) {
	c.DB = db
}

// get context from Context
func (c *Context) GetContext() context.Context {
	return c.Ctx
}

// get db from Context
func (c *Context) GetDB() *gorm.DB {
	return c.DB
}

func (c *Context) GetTxContext(tx *gorm.DB) *Context {
	return &Context{
		DB:                     tx,
		CenterApi:              c.CenterApi,
		Ctx:                    c.Ctx,
		IsCenter:               c.IsCenter,
		ApolloProperties:       c.ApolloProperties,
		EsClient:               c.EsClient,
		ObservableEsClient:     c.ObservableEsClient,
		ObservDataServerClient: c.ObservDataServerClient,
	}
}
