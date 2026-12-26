package skillstore

import (
	"context"
	"fmt"
	"os"
	"strings"

	"github.com/omnitracing/omnitracing/ai/davis-agent/skills"
	"google.golang.org/adk/v2/tool/skilltoolset"
	"google.golang.org/adk/v2/tool/skilltoolset/skill"
)

// NewToolset creates an ADK SkillToolset backed by embedded SRE skills,
// optionally overlaid by an external directory (e.g. Kubernetes ConfigMap mount).
func NewToolset(ctx context.Context, externalDir string) (*skilltoolset.SkillToolset, func(context.Context) error, error) {
	source, err := buildSkillSource(externalDir)
	if err != nil {
		return nil, nil, err
	}

	preloaded, closeFn, err := skill.WithFrontmatterPreloadSource(ctx, source)
	if err != nil {
		return nil, nil, fmt.Errorf("preload SRE skills frontmatter: %w", err)
	}

	ts, err := skilltoolset.New(ctx, skilltoolset.Config{
		Name:   "omnitracing_sre_skills",
		Source: preloaded,
	})
	if err != nil {
		closeQuietly(ctx, closeFn)
		return nil, nil, fmt.Errorf("create ADK skill toolset: %w", err)
	}
	return ts, closeFn, nil
}

func buildSkillSource(externalDir string) (skill.Source, error) {
	embeddedSource := skill.NewFileSystemSource(skills.EmbeddedFS)
	cleanDir := strings.TrimSpace(externalDir)
	if cleanDir == "" {
		return embeddedSource, nil
	}
	info, err := os.Stat(cleanDir)
	if err != nil {
		if os.IsNotExist(err) {
			return embeddedSource, nil
		}
		return nil, fmt.Errorf("stat external skills dir %q: %w", cleanDir, err)
	}
	if !info.IsDir() {
		return embeddedSource, nil
	}
	extSource := skill.NewFileSystemSource(os.DirFS(cleanDir))
	return skill.NewMergedSource(extSource, embeddedSource), nil
}

func closeQuietly(ctx context.Context, fn func(context.Context) error) {
	if fn != nil {
		_ = fn(ctx)
	}
}
