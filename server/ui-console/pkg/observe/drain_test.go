package observe

import (
	"bufio"
	"bytes"
	"encoding/json"
	"fmt"
	"os"
	"strings"
	"testing"
)

var PRIORITY_ORDER = []string{"<Array>", "<Uuid>", "<URL>", "<Ip>", "<String>", "<Date>", "<Time>", "<Number>"}

// 从文件读取日志内容的辅助函数
func readLogsFromFile(filePath string) ([]string, error) {
	file, err := os.Open(filePath)
	if err != nil {
		return nil, err
	}
	defer file.Close()

	var logs []string
	scanner := bufio.NewScanner(file)
	for scanner.Scan() {
		line := strings.TrimSpace(scanner.Text())
		if line != "" {
			logs = append(logs, line)
		}
	}

	if err := scanner.Err(); err != nil {
		return nil, err
	}

	return logs, nil
}

// 测试Drain函数
func TestDrain(t *testing.T) {
	//logPatterns := []string{
	//	`\d+`,                // 数字
	//	`\d+\.\d+\.\d+\.\d+`, // IP地址
	//	`[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}`, // UUID
	//	`\{\s*\x"[^\"]*\"\s*:\s*[^,}]+\s*(?:,\s*\"[^\"]*\"\s*:\s*[^,}]+\s*)*\}`,        // JSON对象
	//	`\[[^\]]*\]`,                  // JSON数组
	//	`\"[^\"]*\"\s*:\s*\"[^\"]*\"`, // JSON键值对
	//}
	var logPatternSort = []string{"<Array>", "<Json_Block>", "<Uuid>", "<URL>", "<Ip>", "<String>", "<Date>", "<Time>", "<Number>", "<Chinese>"}
	logPatternsMap := map[string][]string{
		"<Uuid>":       []string{"[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}"},
		"<Json_Block>": []string{"\\{[^}]*\\}"},
		"<Ip>":         []string{"\\d+\\.\\d+\\.\\d+\\.\\d+", "(?:[0-9a-fA-F]{1,4}:){7}[0-9a-fA-F]{1,4}"},
		"<Date>":       []string{"\\d{4}-\\d{2}-\\d{2}", "^(?:(\\d{4})-(0[1-9]|1[0-2])-(0[1-9]|[12]\\d|3[01])T)?([01]\\d|2[0-3]):([0-5]\\d):([0-5]\\d)(?:Z)?$"},
		"<Time>":       []string{"\\d{2}:\\d{2}:\\d{2}(?:\\.\\d+)?"},
		"<Array>":      []string{`\[[^\]]*\]`, `\[[^\]]*\]`},
		"<Number>":     []string{"\\d+(?:\\.\\d+)+", "\\d+"},
		"<URL>":        []string{`(consumer|dubbo)://\d{1,3}\.\d{1,3}\.\d{1,3}\.\d{1,3}[^\s]+`},
		"<String>":     []string{"Bearer\\s+[A-Za-z0-9\\-+=_\\/.]{10,}", "[a-zA-Z0-9+\\-_.=]{15}"},
		"<Chinese>":    []string{"[\\p{Han}]+"},
	}

	// 从log.txt文件读取日志内容
	logContent, err := readLogsFromFile("/data/log.txt")
	if err != nil {
		t.Fatalf("Failed to read log file: %v", err)
	}

	drain := NewDrain()
	drain = drain.InitDefaultDrain(logPatternsMap, logPatternSort)
	drain.BatchAddLogs(logContent)
	cluster := drain.GetClusters()
	if len(cluster) == 0 {
		return
	}
	for _, c := range cluster {
		fmt.Println(c.Template)
		fmt.Println(c.LogQL)
	}

}

func TestLogFormatQl(t *testing.T) {
	drain := NewDrain()
	log := "this is fake-test-token"
	var logPatternsMap map[string][]string
	logPatternJson := "{\n    \"<Uuid>\": [\n        \"[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}\"\n    ],\n    \"<Ip>\": [\n        \"\\\\d+\\\\.\\\\d+\\\\.\\\\d+\\\\.\\\\d+\"\n    ],\n    \"<String>\":[\n      \"[A-Za-z0-9]{30,}\"\n    ],\n    \"<Date>\": [\n        \"\\\\d{4}-\\\\d{2}-\\\\d{2}\",\n        \"^(?:(\\\\d{4})-(0[1-9]|1[0-2])-(0[1-9]|[12]\\\\d|3[01])T)?([01]\\\\d|2[0-3]):([0-5]\\\\d):([0-5]\\\\d)(?:Z)?$\"\n    ],\n    \"<Time>\": [\n        \"\\\\d{2}:\\\\d{2}:\\\\d{2}(?:\\\\.\\\\d+)?\"\n    ],\n    \"<Number>\": [\n        \"\\\\d+\"\n    ],\n    \"<Array>\": [\n        \"\\\\[[^\\\\]]*\\\\]\",\n        \"\\\\[[^\\\\]]*\\\\]\"\n    ]\n}"
	json.Unmarshal([]byte(logPatternJson), &logPatternsMap)
	drain = drain.InitDrain(10, 0.7, 100, logPatternsMap, PRIORITY_ORDER)
	//drain.SetRegexes(logPatternsMap)
	drain.BatchAddLogs([]string{log})
	logCluster := drain.GetClusters()
	fmt.Println(logCluster)
}

func TestLogMatchValue(t *testing.T) {
	logPatternsMap := map[string][]string{
		"<Uuid>":   []string{"[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}"},
		"<Ip>":     []string{"\\d+\\.\\d+\\.\\d+\\.\\d+"},
		"<Date>":   []string{"\\d{4}-\\d{2}-\\d{2}", "^(?:(\\d{4})-(0[1-9]|1[0-2])-(0[1-9]|[12]\\d|3[01])T)?([01]\\d|2[0-3]):([0-5]\\d):([0-5]\\d)(?:Z)?$"},
		"<Time>":   []string{"\\d{2}:\\d{2}:\\d{2}(?:\\.\\d+)?"},
		"<Array>":  []string{`\[[^\]]*\]`, `\[[^\]]*\]`},
		"<Number>": []string{"\\d+"},
		"<String>": []string{"Bearer\\s+[A-Za-z0-9\\-+=_\\/.]{10,}", "[a-zA-Z0-9+\\\\-_=]{20,}"},
		"<汉字>":     []string{"[\\p{Han}]"},
	}
	t.Log("=== 批量聚类测试 ===")
	// 从log.txt文件读取日志内容
	logContent, _ := readLogsFromFile("/data/log.txt")
	drain := NewDrain()
	drain = drain.InitDrain(10, 0.7, 100, logPatternsMap, PRIORITY_ORDER)
	drain.BatchAddLogs(logContent)
	logCluster := drain.GetClusters()
	fmt.Println(logCluster)
	logFormatList := drain.FindMatchValue(logContent, 3, "<String>")
	drain.Reset()
	fmt.Println(logFormatList)
}

func TestJsonBlockReplaceValue(t *testing.T) {
	t.Log("=== 批量聚类测试 ===")
	// 从log.txt文件读取日志内容
	logContent, _ := readLogsFromFile("/data/log.txt")
	drain := NewDrain()
	for _, log := range logContent {
		logResult := drain.replaceJsonBlock(log)
		fmt.Println(logResult)
	}
	drain.Reset()
}

func TestDrainLongLogTruncation(t *testing.T) {
	// 测试长日志截断功能
	drain := NewDrain(
		WithDepth(4), // 设置较小的深度来测试截断
		WithSimTh(0.6),
		WithMaxChild(10),
	)

	// 长日志，分词后超过深度限制
	longLog := "ERROR 2024-01-15 10:30:45 User authentication failed for user john.doe from IP 192.168.1.100 with session ID abc123-def456-ghi789"

	// 测试tokenize函数
	tokens := drain.tokenize(longLog)

	// 验证结果：前3个token + <*> 表示被截断的部分
	expectedTokens := []string{"ERROR", "2024-01-15", "10:30:45", "<*>"}

	if len(tokens) != len(expectedTokens) {
		t.Errorf("Expected %d tokens, got %d", len(expectedTokens), len(tokens))
	}

	for i, token := range tokens {
		if token != expectedTokens[i] {
			t.Errorf("Token %d: expected '%s', got '%s'", i, expectedTokens[i], token)
		}
	}

	// 验证聚类模板
	drain.AddLog(longLog)
	clusters := drain.GetClusters()

	if len(clusters) != 1 {
		t.Errorf("Expected 1 cluster, got %d", len(clusters))
		return
	}

	expectedTemplate := "ERROR 2024-01-15 10:30:45 <*>"
	if clusters[0].Template != expectedTemplate {
		t.Errorf("Template mismatch: expected '%s', got '%s'", expectedTemplate, clusters[0].Template)
	}
}

func TestArrayPatternMatching(t *testing.T) {
	// 测试Array正则表达式能正确匹配各种数组格式
	drain := NewDrain(
		WithDepth(10),
		WithSimTh(0.6),
		WithMaxChild(10),
	)

	// 各种数组格式的测试数据
	testLogs := []string{
		"JSON array: [1, 2, 3, 4, 5]",
		"JSON array: [\"a\", \"b\", \"c\"]",
		"Complex JSON: {\"users\":[{\"id\":1,\"name\":\"Alice\"},{\"id\":2,\"name\":\"Bob\"}],\"total\":2}",
		"Empty array: []",
		"Nested array: [[1, 2], [3, 4]]",
		"Mixed array: [1, \"text\", true, null]",
		"Array with spaces: [ 1 , 2 , 3 ]",
		"Single element: [42]",
		"Large array: [1,2,3,4,5,6,7,8,9,10]",
	}

	for _, log := range testLogs {
		// 测试tokenize函数是否能正确识别数组
		tokens := drain.tokenize(log)

		// 检查是否将数组内容替换为<Array>
		arrayFound := false
		for _, token := range tokens {
			if token == "<Array>" {
				arrayFound = true
				break
			}
		}

		if !arrayFound {
			t.Errorf("Array pattern not matched in log: %s", log)
			t.Logf("Tokens: %v", tokens)
		}
	}

	t.Log("All array patterns matched successfully")
}

func TestIpPriorityOverNumber(t *testing.T) {
	// 测试IP地址识别优先级高于数字
	drain := NewDrain(
		WithDepth(10),
		WithSimTh(0.6),
		WithMaxChild(10),
	)

	// 定义正则表达式模式（与主测试一致）
	logPatternsMap := map[string][]string{
		"<Uuid>":   []string{"[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}"},
		"<Ip>":     []string{"\\d+\\.\\d+\\.\\d+\\.\\d+"},
		"<Date>":   []string{"\\d{4}-\\d{2}-\\d{2}", "^(?:(\\d{4})-(0[1-9]|1[0-2])-(0[1-9]|[12]\\d|3[01])T)?([01]\\d|2[0-3]):([0-5]\\d):([0-5]\\d)(?:Z)?$"},
		"<Time>":   []string{"\\d{2}:\\d{2}:\\d{2}(?:\\.\\d+)?"},
		"<Array>":  []string{`\[[^\]]*\]`, `\[[^\]]*\]`},
		"<Number>": []string{"\\d+"},
		"<String>": []string{"[A-Za-z0-9]{30,}"},
	}

	// 创建Drain实例时直接应用正则表达式配置
	drain = NewDrain(
		WithDepth(10),
		WithSimTh(0.6),
		WithMaxChild(10),
		WithRegexes(logPatternsMap),
	)

	// 测试包含IP地址的日志
	testLogs := []string{
		"fake-test-token",
		"Error connecting to 10.0.0.1:3306",
		"Request from 172.16.254.1 to 8.8.8.8",
		"IP address 255.255.255.255 is invalid",
		"Server running on 0.0.0.0:80",
	}

	for _, log := range testLogs {
		tokens := drain.tokenize(log)

		// 检查IP地址是否被正确识别为<Ip>而不是<Number>
		ipFound := false
		numberFound := false

		for _, token := range tokens {
			if token == "<Ip>" {
				ipFound = true
			}
			if token == "<Number>" {
				numberFound = true
			}
		}

		// IP地址应该被识别为<Ip>，不应该有<Number>出现在IP位置
		if !ipFound {
			t.Errorf("IP address not correctly identified in log: %s", log)
			t.Logf("Tokens: %v", tokens)
		}

		// 如果有端口号，应该被识别为<Number>
		if strings.Contains(log, ":") && !numberFound {
			// 检查端口号是否被识别
			portFound := false
			for _, token := range tokens {
				if token == "<Number>" {
					portFound = true
					break
				}
			}
			if !portFound {
				t.Errorf("Port number not correctly identified in log: %s", log)
				t.Logf("Tokens: %v", tokens)
			}
		}
	}

	t.Log("IP address priority test completed successfully")
}

func TestClusterTemplateWithEllipsis(t *testing.T) {
	// 测试cluster模板在截断时显示省略号
	drain := NewDrain(
		WithDepth(4), // 设置较小的深度来测试截断
		WithSimTh(0.6),
		WithMaxChild(10),
	)

	// 长日志，分词后超过深度限制
	longLogs := []string{
		"ERROR 2024-01-15 10:30:45 User authentication failed for user john.doe from IP 192.168.1.100 with session ID abc123-def456-ghi789",
		"INFO 2024-03-20 15:30:25 Database connection established successfully with connection pool size of 50 and timeout of 30 seconds",
		"WARNING 2024-02-10 09:15:30 Memory usage exceeded threshold of 80% current usage is 85% please check application performance",
	}

	// 批量添加日志
	drain.BatchAddLogs(longLogs)

	// 获取聚类结果
	clusters := drain.GetClusters()

	if len(clusters) == 0 {
		t.Error("Expected at least one cluster, but got none")
		return
	}

	// 验证每个cluster的模板是否在截断时包含省略号
	for i, cluster := range clusters {
		t.Logf("Cluster %d: template='%s', count=%d", i+1, cluster.Template, cluster.Count)

		// 检查模板是否包含<*>（表示有截断）
		if strings.Contains(cluster.Template, "<*>") {
			// 如果包含<*>，应该也包含省略号
			if !strings.Contains(cluster.Template, "...") {
				t.Errorf("Cluster template contains <*> but missing ellipsis: %s", cluster.Template)
			} else {
				t.Logf("✓ Cluster correctly shows ellipsis for truncated content")
			}
		} else {
			t.Logf("✓ Cluster has no truncation, no ellipsis needed")
		}
	}

	// 验证具体的模板格式
	if !strings.Contains(clusters[0].Template, "...") {
		t.Errorf("Expected template to contain ellipsis, got: %s", clusters[0].Template)
	}

	t.Log("Cluster template ellipsis test completed successfully")
}

func TestIdentifyWildcards(t *testing.T) {
	drain := NewDrain()

	// 测试用例
	testCases := []struct {
		template    string
		expected    []string
		description string
	}{
		{
			template:    "ERROR <Date> <Time> User authentication failed for <String> from IP <Ip>",
			expected:    []string{"<Date>", "<Time>", "<String>", "<Ip>"},
			description: "包含多个通配符的模板",
		},
		{
			template:    "INFO <Json_Block> processed successfully",
			expected:    []string{"<Json_Block>"},
			description: "包含Json_Block的模板",
		},
		{
			template:    "WARNING <Array> contains invalid data",
			expected:    []string{"<Array>"},
			description: "包含Array的模板",
		},
		{
			template:    "DEBUG <Number> requests per second",
			expected:    []string{"<Number>"},
			description: "包含Number的模板",
		},
		{
			template:    "ERROR 2024-01-15 10:30:45 User authentication failed",
			expected:    []string{},
			description: "不包含通配符的模板",
		},
		{
			template:    "<Uuid> <URL> <Date> <Time> <Ip> <Number> <String>",
			expected:    []string{"<Uuid>", "<URL>", "<Date>", "<Time>", "<Ip>", "<Number>", "<String>"},
			description: "包含所有类型通配符的模板",
		},
		{
			template:    "<Ip> <Ip> <Ip> repeated wildcards",
			expected:    []string{"<Ip>"},
			description: "重复通配符的去重测试",
		},
	}

	for _, tc := range testCases {
		t.Run(tc.description, func(t *testing.T) {
			result := drain.IdentifyWildcards(tc.template)

			// 检查结果长度
			if len(result) != len(tc.expected) {
				t.Errorf("Expected %d wildcards, got %d. Expected: %v, Got: %v",
					len(tc.expected), len(result), tc.expected, result)
				return
			}

			// 检查每个通配符
			for i, expectedWildcard := range tc.expected {
				if result[i] != expectedWildcard {
					t.Errorf("Wildcard mismatch at index %d: expected %s, got %s",
						i, expectedWildcard, result[i])
				}
			}

			t.Logf("✓ %s: template='%s', wildcards=%v", tc.description, tc.template, result)
		})
	}
}

func TestGetWildcardInfo(t *testing.T) {
	drain := NewDrain()

	// 测试用例
	testCases := []struct {
		template         string
		index            int
		expectedWildcard string
		expectedCount    int
		description      string
	}{
		{
			template:         "ERROR <Date> <Time> User authentication failed for <String> from IP <Ip>",
			index:            0,
			expectedWildcard: "<Date>",
			expectedCount:    1,
			description:      "获取第一个通配符",
		},
		{
			template:         "ERROR <Date> <Time> User authentication failed for <String> from IP <Ip>",
			index:            1,
			expectedWildcard: "<Time>",
			expectedCount:    1,
			description:      "获取第二个通配符",
		},
		{
			template:         "ERROR <Date> <Time> User authentication failed for <String> from IP <Ip>",
			index:            3,
			expectedWildcard: "<Ip>",
			expectedCount:    1,
			description:      "获取第四个通配符",
		},
		{
			template:         "<Ip> <Ip> <Ip> repeated wildcards",
			index:            1,
			expectedWildcard: "<Ip>",
			expectedCount:    2,
			description:      "获取重复通配符中的第二个",
		},
		{
			template:         "<Ip> <Ip> <Ip> repeated wildcards",
			index:            2,
			expectedWildcard: "<Ip>",
			expectedCount:    3,
			description:      "获取重复通配符中的第三个",
		},
		{
			template:         "Simple log without wildcards",
			index:            0,
			expectedWildcard: "",
			expectedCount:    -1,
			description:      "无通配符的模板",
		},
		{
			template:         "ERROR <Date> <Time> User authentication failed",
			index:            5,
			expectedWildcard: "",
			expectedCount:    -1,
			description:      "索引超出范围",
		},
	}

	for _, tc := range testCases {
		t.Run(tc.description, func(t *testing.T) {
			wildcard, typeCount, stats := drain.GetWildcardInfo(tc.template, tc.index)

			// 检查通配符
			if wildcard != tc.expectedWildcard {
				t.Errorf("Wildcard mismatch: expected '%s', got '%s'", tc.expectedWildcard, wildcard)
			}

			// 检查类型计数
			if typeCount != tc.expectedCount {
				t.Errorf("Type count mismatch: expected %d, got %d", tc.expectedCount, typeCount)
			}

			// 检查统计信息
			if tc.expectedWildcard != "" && tc.expectedCount != -1 {
				if stats == nil {
					t.Error("Expected stats map, got nil")
				} else if count, exists := stats[tc.expectedWildcard]; !exists {
					t.Errorf("Expected wildcard %s in stats, but not found", tc.expectedWildcard)
				} else if count < tc.expectedCount {
					t.Errorf("Stats count for %s should be at least %d, got %d", tc.expectedWildcard, tc.expectedCount, count)
				}
			}

			t.Logf("✓ %s: index=%d, wildcard='%s', typeCount=%d, stats=%v",
				tc.description, tc.index, wildcard, typeCount, stats)
		})
	}
}

func printPrettyJSON(jsonBytes []byte) {
	var prettyJSON bytes.Buffer
	if err := json.Indent(&prettyJSON, jsonBytes, "", "    "); err != nil {
		fmt.Printf("JSON 解析失败：%v，原始内容：%s\n", err, string(jsonBytes))
		return
	}
	fmt.Println(prettyJSON.String())
}
