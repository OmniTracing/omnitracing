package models

import (
	"errors"
	"time"

	"github.com/ccfos/nightingale/v6/pkg/ctx"
	"gorm.io/gorm"
)

type ObTarget struct {
	Id           int64     `json:"id" gorm:"primaryKey"`
	ProjectId    int64     `json:"project_id"`
	BizGroupId   int64     `json:"biz_group_id"`
	TargetId     string    `json:"target_id"`
	TargetType   string    `json:"target_type"`
	Language     string    `json:"language"`
	Alias        string    `json:"alias"`
	Protocol     string    `json:"protocol"`
	IngestMethod string    `json:"ingest_method"`
	IngestStatus int       `json:"ingest_status"`
	ProbeType    string    `json:"probe_type"`
	GitUrl       string    `json:"git_url"`
	CreateBy     string    `json:"create_by"`
	CreateAt     time.Time `json:"create_at"`
	UpdateBy     string    `json:"update_by"`
	UpdateAt     time.Time `json:"update_at"`
	Deleted      string    `json:"deleted"`
}

func (o *ObTarget) TableName() string {
	return "ob_targets"
}

type ObTargetQuery struct {
	ProjectId   int64    `json:"project_id"`
	TargetId    string   `json:"target_id"`
	TargetTypes []string `json:"target_types"`
	Language    string   `json:"language"`
	Protocol    string   `json:"protocol"`
}

func (o *ObTarget) Create(ctx *ctx.Context) error {
	o.CreateAt = time.Now()
	o.UpdateAt = time.Now()
	return DB(ctx).Create(o).Error
}

func (o *ObTarget) Update(ctx *ctx.Context, updates map[string]interface{}) error {
	updates["update_at"] = time.Now()
	return DB(ctx).Model(o).Updates(updates).Error
}

func (o *ObTarget) Delete(ctx *ctx.Context) error {
	return DB(ctx).Delete(o).Error
}

func ObTargetGetByTargetId(ctx *ctx.Context, targetId string) (*ObTarget, error) {
	var target ObTarget
	err := DB(ctx).Where("target_id = ?", targetId).First(&target).Error
	if err != nil {
		return nil, err
	}
	return &target, nil
}

// ObTargetGetByTargetIdOrNil 根据 targetId 查询，记录不存在时返回 nil, nil
func ObTargetGetByTargetIdOrNil(ctx *ctx.Context, targetId string) (*ObTarget, error) {
	var target ObTarget
	err := DB(ctx).Where("target_id = ? and deleted = 'n' ", targetId).First(&target).Error
	if err != nil {
		if errors.Is(err, gorm.ErrRecordNotFound) {
			return nil, nil
		}
		return nil, err
	}
	return &target, nil
}

func ObTargetGets(ctx *ctx.Context, query *ObTargetQuery) ([]*ObTarget, error) {
	var targets []*ObTarget
	err := buildObTargetWhere(ctx, query).
		Order("update_at desc").
		Find(&targets).Error
	return targets, err
}

func ObTargetPageQuery(ctx *ctx.Context, query *ObTargetQuery, limit, offset int) ([]*ObTarget, error) {
	var targets []*ObTarget
	err := buildObTargetWhere(ctx, query).
		Limit(limit).
		Offset(offset).
		Order("update_at desc").
		Find(&targets).Error
	return targets, err
}

func ObTargetCount(ctx *ctx.Context, query *ObTargetQuery) (int64, error) {
	var count int64
	err := buildObTargetWhere(ctx, query).Count(&count).Error
	return count, err
}

func buildObTargetWhere(ctx *ctx.Context, query *ObTargetQuery) *gorm.DB {
	session := DB(ctx).Model(&ObTarget{})
	if query.ProjectId != 0 {
		session = session.Where("project_id = ?", query.ProjectId)
	}
	if query.TargetId != "" {
		session = session.Where("target_id LIKE ?", "%"+query.TargetId+"%")
	}
	if len(query.TargetTypes) > 0 {
		session = session.Where("target_type IN ?", query.TargetTypes)
	}
	if query.Language != "" {
		session = session.Where("language = ?", query.Language)
	}
	if query.Protocol != "" {
		session = session.Where("protocol = ?", query.Protocol)
	}
	session = session.Where("deleted = ?", "n")
	return session
}
