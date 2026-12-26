package skills

import "embed"

// EmbeddedFS bundles the built-in OmniTracing SRE skills and reference catalogs.
//
//go:embed */SKILL.md */references/*.md
var EmbeddedFS embed.FS
