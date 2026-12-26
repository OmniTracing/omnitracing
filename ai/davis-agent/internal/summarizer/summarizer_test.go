package summarizer_test

import (
	"encoding/json"
	"testing"

	"github.com/omnitracing/omnitracing/ai/davis-agent/internal/summarizer"
)

func TestParseAndValidateStripsCodeFenceAndNormalizesConfidence(t *testing.T) {
	raw := "```json\n" + `{
  "confidence": "高",
  "alertDigest": "order-service HTTP 5xx 错误率飙升至 38%",
  "directCause": "下游 MySQL 连接池耗尽导致获取连接超时",
  "keyEvidence": ["apm_db_sql 数据库等待连接请求数达 64", "trace 4bf92f3577b34da6a3ce929d0e0e4736 报错 HikariPool timeout"],
  "recommendations": ["临时调大 Hikari maximumPoolSize 并限流", "排查慢 SQL 补齐联合索引"]
}` + "\n```"

	got, canonical, err := summarizer.ParseAndValidate(raw)
	if err != nil {
		t.Fatalf("ParseAndValidate unexpected error: %v", err)
	}
	if got.Confidence != "HIGH" {
		t.Fatalf("expected confidence HIGH, got %q", got.Confidence)
	}
	if len(got.KeyEvidence) != 2 || len(got.Recommendations) != 2 {
		t.Fatalf("unexpected evidence/recommendations counts: %+v", got)
	}
	var roundTrip summarizer.SimplificationSummary
	if err := json.Unmarshal([]byte(canonical), &roundTrip); err != nil {
		t.Fatalf("canonical output must be valid json: %v", err)
	}
}

func TestParseAndValidateRejectsInvalidOrEmptyPayload(t *testing.T) {
	if _, _, err := summarizer.ParseAndValidate("not-json"); err == nil {
		t.Fatal("expected error for invalid json")
	}
	if _, _, err := summarizer.ParseAndValidate(`{"confidence":"HIGH"}`); err == nil {
		t.Fatal("expected error when both directCause and alertDigest are blank")
	}
}
