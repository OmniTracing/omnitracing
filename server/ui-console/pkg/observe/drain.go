package observe

import (
	"encoding/json"
	"github.com/toolkits/pkg/logger"
	"net/http"
	"regexp"
	"sort"
	"strings"
	"sync"
)

// 常量定义
const (
	DefaultDepth    = 4              // 日志模板树默认深度
	DefaultSimTh    = 0.8            // 相似度阈值
	DefaultMaxChild = 100            // 每个节点最大子节点数
	Wildcard        = "<*>"          // 通配符（替换变量部分）
	JsonBlock       = "<Json_Block>" // 通配符（替换变量部分）
	Array           = "<Array>"      // 通配符（替换变量部分）
	AND             = " and "
)

type LogPlaceHolder struct {
	MatchValue string `json:"matchValue"` // 日志内容
	Count      int    `json:"count"`      // 关键字出现次数
}

// LogCluster 日志聚类结果（简化版，仅保留核心信息，减少内存占用）
type LogCluster struct {
	Template string `json:"template"` // 聚类模板
	Count    int    `json:"count"`    // 该模板的日志数量
	LogQL    string `json:"logQl"`    // 查询语法
}

// Node 日志模板树节点
type Node struct {
	Token    string           // 当前节点的日志分词
	Children map[string]*Node // 子节点映射
	Cluster  *LogCluster      // 该节点对应的聚类（叶子节点有效）
}

// Drain Drain算法核心结构体（无状态化，支持重置）
type Drain struct {
	root            *Node                       // 模板树根节点
	depth           int                         // 树的最大深度
	simTh           float64                     // 相似度阈值
	maxChild        int                         // 每个节点最大子节点数
	regex           *regexp.Regexp              // 变量替换正则（匹配数字/IP等）
	regexes         []*regexp.Regexp            // 多个正则表达式组合
	regexesMap      map[string][]*regexp.Regexp // 多个正则表达式组合
	mu              sync.RWMutex                // 并发安全锁
	regexesSortList []string                    // 正则表达式排序列表
}

// NewDrain 创建Drain实例
func NewDrain(opts ...func(*Drain)) *Drain {
	d := &Drain{
		depth:      DefaultDepth,
		simTh:      DefaultSimTh,
		maxChild:   DefaultMaxChild,
		regexesMap: make(map[string][]*regexp.Regexp), // 初始化regexesMap
	}
	d.resetInternal() // 初始化空树
	// 应用自定义配置
	for _, opt := range opts {
		opt(d)
	}
	return d
}

// WithDepth 设置树深度
func WithDepth(depth int) func(*Drain) {
	return func(d *Drain) {
		d.depth = depth
	}
}

// WithSimTh 设置相似度阈值
func WithSimTh(simTh float64) func(*Drain) {
	return func(d *Drain) {
		d.simTh = simTh
	}
}

// WithMaxChild 设置最大子节点数
func WithMaxChild(maxChild int) func(*Drain) {
	return func(d *Drain) {
		d.maxChild = maxChild
	}
}

// WithRegexes 设置多个正则表达式（组合模式）
func WithRegexes(regexesMap map[string][]string) func(*Drain) {
	return func(d *Drain) {
		for wildCard, patterns := range regexesMap {
			var regexpArr = make([]*regexp.Regexp, 0, len(patterns))
			for i := range patterns {
				regexpItem := regexp.MustCompile(patterns[i])
				regexpArr = append(regexpArr, regexpItem)
			}
			d.regexesMap[wildCard] = regexpArr
		}
		// 更新主正则表达式为组合模式
		d.updateCombinedRegex()
	}
}

// GetRegexInfo 获取当前使用的正则表达式信息
func (d *Drain) GetRegexInfo() []string {
	d.mu.RLock()
	defer d.mu.RUnlock()

	regexInfo := make([]string, len(d.regexes))
	for i, re := range d.regexes {
		regexInfo[i] = re.String()
	}
	return regexInfo
}

// GetCombinedRegex 获取组合后的正则表达式
func (d *Drain) GetCombinedRegex() string {
	d.mu.RLock()
	defer d.mu.RUnlock()

	if d.regex == nil {
		return ""
	}
	return d.regex.String()
}

// 更新组合正则表达式
func (d *Drain) updateCombinedRegex() {
	if len(d.regexes) == 0 {
		return
	}

	// 如果只有一个正则表达式，直接使用
	if len(d.regexes) == 1 {
		d.regex = d.regexes[0]
		return
	}

	// 多个正则表达式组合成一个大正则表达式
	patterns := make([]string, len(d.regexes))
	for i, re := range d.regexes {
		patterns[i] = re.String()
	}

	// 使用|操作符组合所有正则表达式
	combinedPattern := strings.Join(patterns, "|")
	d.regex = regexp.MustCompile(combinedPattern)
}

// 内部重置方法（清空模板树，释放内存）
func (d *Drain) resetInternal() {
	d.root = &Node{
		Token:    "",
		Children: make(map[string]*Node),
	}
}

// Reset 对外暴露的重置方法（清空所有聚类数据，释放内存）
func (d *Drain) Reset() {
	d.mu.Lock()
	defer d.mu.Unlock()
	d.resetInternal()
}

// LoadClusters 将聚类结果重新加载到drain中，恢复计算状态
func (d *Drain) LoadClusters(clusters []*LogCluster) error {
	d.mu.Lock()
	defer d.mu.Unlock()

	// 重置当前状态
	d.resetInternal()

	// 遍历所有聚类，重新构建模板树
	for _, cluster := range clusters {
		if cluster == nil || cluster.Template == "" {
			continue
		}

		// 解析模板字符串，重新分词
		template := cluster.Template
		// 如果模板包含省略号，需要去掉
		if strings.HasSuffix(template, " ...") {
			template = strings.TrimSuffix(template, " ...")
		}

		// 分词处理（使用与AddLog相同的逻辑）
		tokens := d.tokenize(template)
		if len(tokens) == 0 {
			continue
		}

		currentNode := d.root
		// 重建模板树节点
		for i, token := range tokens {
			// 检查子节点是否存在，不存在则创建
			if _, ok := currentNode.Children[token]; !ok {
				// 子节点数超过最大值，用通配符替换
				if len(currentNode.Children) >= d.maxChild {
					token = Wildcard
				}
				currentNode.Children[token] = &Node{
					Token:    token,
					Children: make(map[string]*Node),
				}
			}
			currentNode = currentNode.Children[token]

			// 最后一个token，设置聚类信息
			if i == len(tokens)-1 {
				currentNode.Cluster = &LogCluster{
					Template: cluster.Template,
					Count:    cluster.Count,
					LogQL:    cluster.LogQL,
				}
			}
		}
	}

	return nil
}

// 将日志模版转换为logQL
func (d *Drain) LogTemplateConvertToLogQl(logTemplate string) string {
	// 添加异常处理，类似Java的try-catch
	defer func() {
		if r := recover(); r != nil {
			// 记录异常信息，但继续执行不中断程序
			// 这里可以根据需要添加日志记录
			logger.Errorf("LogTemplateConvertToLogQl panic recovered: %v, template: %s", r, logTemplate)
		}
	}()

	// 重建模板树节点
	logTemplateArr := strings.Split(logTemplate, " ")
	logQl := ""

	//针对单一json或者array类型日志，优化查询语句
	if len(logTemplateArr) == 1 && logTemplateArr[0] == JsonBlock {
		return "pattern_match_prefix(\"{\") AND pattern_match_suffix(\"}\")"
	}

	if len(logTemplateArr) == 1 && logTemplateArr[0] == Array {
		return "pattern_match_prefix(\"[\") AND pattern_match_suffix(\"]\")"
	}

	for _, logItem := range logTemplateArr {
		// 如果是通配符，跳过
		if logItem == Wildcard || logItem == "..." {
			continue
		}
		containRegexWildCard := false
		// 检查regexesMap是否为空，避免空指针解引用
		if d.regexesMap != nil {
			for wildCard := range d.regexesMap {
				if logItem == wildCard || strings.Contains(logItem, wildCard) || strings.Contains(logItem, JsonBlock) {
					containRegexWildCard = true
				}
			}
		}
		if containRegexWildCard {
			logger.Warning("计算不出模版:%s", logItem)
			continue
		}
		logQl = logQl + "'" + logItem + "'" + AND
	}
	if strings.HasSuffix(logQl, AND) {
		logQl = logQl[0 : len(logQl)-len(AND)]
	}
	return logQl
}

// LoadClustersFromJSON 从JSON字符串加载聚类状态
func (d *Drain) LoadClustersFromJSON(jsonStr string) error {
	var clusters []*LogCluster
	err := json.Unmarshal([]byte(jsonStr), &clusters)
	if err != nil {
		return err
	}
	return d.LoadClusters(clusters)
}

// ExportClustersToJSON 将当前聚类状态导出为JSON字符串
func (d *Drain) ExportClustersToJSON() (string, error) {
	clusters := d.GetClusters()
	jsonBytes, err := json.Marshal(clusters)
	if err != nil {
		return "", err
	}
	return string(jsonBytes), nil
}

// 判断字符串本身是否是完整json格式
func (d *Drain) checkIsJsonBlock(input string) bool {
	// 首先检查字符串是否以 { 或 [ 开头，以 } 或 ] 结尾
	trimmed := strings.TrimSpace(input)
	if (strings.HasPrefix(trimmed, "{") && strings.HasSuffix(trimmed, "}")) ||
		(strings.HasPrefix(trimmed, "[") && strings.HasSuffix(trimmed, "]")) {
		// 尝试解析为JSON来验证格式
		var jsonData interface{}
		err := json.Unmarshal([]byte(trimmed), &jsonData)
		return err == nil
	}
	return false
}

func (d *Drain) replaceJsonBlock(input string) string {
	// 使用正则表达式匹配JSON对象和数组
	jsonObjRegex := regexp.MustCompile(`\{[^{}]*\}`)
	result := input

	// 匹配并替换JSON对象
	for {
		matches := jsonObjRegex.FindAllStringIndex(result, -1)
		if matches == nil {
			break
		}

		// 从后往前替换，避免索引变化
		for i := len(matches) - 1; i >= 0; i-- {
			match := matches[i]
			result = result[:match[0]] + JsonBlock + result[match[1]:]
		}
	}

	return result
}

// 分词并替换变量（核心预处理步骤）
func (d *Drain) tokenize(log string) []string {
	// 使用组合正则表达式替换变量为通配符（按优先级顺序匹配）
	normalized := log
	normalized = d.replaceJsonBlock(normalized)
	// 定义正则表达式匹配的优先级顺序（从具体到一般）
	for _, wildCard := range d.regexesSortList {
		regexpItems, exists := d.regexesMap[wildCard]
		if !exists {
			continue
		}
		for _, regexpItem := range regexpItems {
			normalized = regexpItem.ReplaceAllString(normalized, wildCard)
		}
	}

	// 按空格、逗号、等于号分词（支持更多分隔符）
	tokens := strings.FieldsFunc(normalized, func(r rune) bool {
		return r == ' ' || r == ',' || r == '=' || r == '，' || r == ':' || r == '：'
	})

	// 限制分词长度（不超过树深度的两倍）
	if len(tokens) > d.depth*2 {
		// 保留前d.depth-1个token，最后一个用<*>表示被截断的部分
		tokens = tokens[:d.depth*2-1]
		tokens = append(tokens, Wildcard)
	}
	return tokens
}

func (d *Drain) FindMatchValue(logArr []string, wildCardIndex int, wildCardName string) []LogPlaceHolder {
	if wildCardIndex < 0 {
		return nil
	}
	var logPlaceHolders []LogPlaceHolder
	for _, log := range logArr {
		//var allMatchValues []string
		for _, wildCard := range d.regexesSortList {
			regexpItems, exists := d.regexesMap[wildCard]
			if !exists {
				continue
			}
			var wildCardMatchValues []string

			wildCardMatchTimes := 0
			for _, regexpItem := range regexpItems {
				matchValues := regexpItem.FindAllString(log, -1)
				if matchValues == nil {
					continue
				}
				wildCardMatchTimes++
				for _, matchValue := range matchValues {
					//allMatchValues = append(allMatchValues, matchValue)
					wildCardMatchValues = append(wildCardMatchValues, matchValue)
				}
			}

			//没有命中匹配值，跳过当前通配符，继续处理下一个
			if wildCardMatchTimes == 0 {
				continue
			}

			//如果这个是预期的匹配符
			if wildCard == wildCardName && wildCardIndex < len(wildCardMatchValues) {
				matchValue := wildCardMatchValues[wildCardIndex]
				logPlaceHolder := new(LogPlaceHolder)
				logPlaceHolder.MatchValue = matchValue
				logPlaceHolders = append(logPlaceHolders, *logPlaceHolder)
			}

			// 替换通配符
			for _, regexpItem := range regexpItems {
				log = regexpItem.ReplaceAllString(log, wildCard)
			}
		}

		// 通配符与预期相符 且是位于第n个命中的数值
		//if placeHolderIndex < len(allMatchValues) {
		//	logPlaceHolder := new(LogPlaceHolder)
		//	logPlaceHolder.MatchValue = allMatchValues[placeHolderIndex]
		//	logPlaceHolders = append(logPlaceHolders, *logPlaceHolder)
		//}

	}

	// 统计每个matchValue的出现次数
	countMap := make(map[string]int)
	for _, item := range logPlaceHolders {
		countMap[item.MatchValue]++
	}

	// 去重 + 排序
	var resultHolderList []LogPlaceHolder
	for value, count := range countMap {
		logPlaceHolder := LogPlaceHolder{
			MatchValue: value,
			Count:      count,
		}
		resultHolderList = append(resultHolderList, logPlaceHolder)
	}

	// 按Count倒序排序
	sort.Slice(resultHolderList, func(i, j int) bool {
		return resultHolderList[i].Count > resultHolderList[j].Count
	})

	return resultHolderList
}

// 计算两个token列表的相似度
func (d *Drain) calculateSimilarity(tokens1, tokens2 []string) float64 {
	if len(tokens1) == 0 || len(tokens2) == 0 {
		return 0.0
	}
	minLen := len(tokens1)
	if len(tokens2) < minLen {
		minLen = len(tokens2)
	}
	match := 0
	for i := 0; i < minLen; i++ {
		if tokens1[i] == tokens2[i] {
			match++
		}
	}
	return float64(match) / float64(max(len(tokens1), len(tokens2)))
}

// 查找最相似的聚类
func (d *Drain) findMostSimilarCluster(node *Node, tokens []string) *LogCluster {
	var bestCluster *LogCluster
	maxSim := 0.0

	// 遍历当前节点的所有子节点
	for _, child := range node.Children {
		// 叶子节点（有聚类）才计算相似度
		if child.Cluster != nil {
			clusterTokens := d.tokenize(child.Cluster.Template)
			sim := d.calculateSimilarity(tokens, clusterTokens)
			if sim > maxSim && sim >= d.simTh {
				maxSim = sim
				bestCluster = child.Cluster
			}
		}
		// 递归查找子节点
		if child.Cluster == nil {
			if c := d.findMostSimilarCluster(child, tokens); c != nil {
				clusterTokens := d.tokenize(c.Template)
				sim := d.calculateSimilarity(tokens, clusterTokens)
				if sim > maxSim && sim >= d.simTh {
					maxSim = sim
					bestCluster = c
				}
			}
		}
	}
	return bestCluster
}

// AddLog 添加单条日志到聚类（简化版，不存储原始日志，减少内存）
func (d *Drain) AddLog(log string) {
	d.mu.Lock()
	defer d.mu.Unlock()

	tokens := d.tokenize(log)
	if len(tokens) == 0 {
		return
	}

	currentNode := d.root
	// 1. 遍历token，查找/创建模板树节点
	for i, token := range tokens {
		// 最后一个token，尝试找相似聚类
		if i == len(tokens)-1 {
			// 查找当前节点下最相似的聚类
			similarCluster := d.findMostSimilarCluster(currentNode, tokens)
			if similarCluster != nil {
				// 匹配到相似聚类，仅更新计数（不存储原始日志）
				similarCluster.Count++
				return
			}
		}

		// 2. 创建子节点（如果不存在）
		if _, ok := currentNode.Children[token]; !ok {
			// 子节点数超过最大值，用通配符替换
			if len(currentNode.Children) >= d.maxChild {
				token = Wildcard
			}
			// 初始化新节点
			currentNode.Children[token] = &Node{
				Token:    token,
				Children: make(map[string]*Node),
			}
		}
		currentNode = currentNode.Children[token]

		// 3. 最后一个token，创建新聚类（仅存模板和计数）
		if i == len(tokens)-1 {
			template := strings.Join(tokens, " ")
			// 如果模板包含<*>表示有截断，添加省略号表示有内容被省略
			if strings.Contains(template, Wildcard) {
				template += " ..."
			}
			currentNode.Cluster = &LogCluster{
				Template: template,
				Count:    1,
			}
		}
	}
}

// BatchAddLogs 批量添加日志（适配1k条批量处理场景）
func (d *Drain) BatchAddLogs(logs []string) {
	for _, log := range logs {
		trimmedLog := strings.TrimSpace(log)
		if trimmedLog == "" {
			return
		}
		d.AddLog(trimmedLog)
	}
}

// GetClusters 获取所有聚类结果（排序后返回）
func (d *Drain) GetClusters() []*LogCluster {
	d.mu.RLock()
	defer d.mu.RUnlock()

	var clusters []*LogCluster
	// 递归遍历模板树，收集所有聚类
	var traverse func(node *Node)
	traverse = func(node *Node) {
		if node.Cluster != nil {
			clusters = append(clusters, node.Cluster)
		}
		for _, child := range node.Children {
			traverse(child)
		}
	}
	traverse(d.root)

	// 按聚类数量降序排序
	sort.Slice(clusters, func(i, j int) bool {
		return clusters[i].Count > clusters[j].Count
	})
	//拼写日志查询语句
	for i := range clusters {
		clusters[i].LogQL = d.LogTemplateConvertToLogQl(clusters[i].Template)
	}
	return clusters
}

// IdentifyWildcards 识别template字符串中所有包含<>符号的通配符内容
func (d *Drain) IdentifyWildcards(template string) []string {
	// 使用正则表达式匹配所有<...>格式的通配符
	re := regexp.MustCompile(`<[^>]+>`)
	matches := re.FindAllString(template, -1)

	var result []string
	for _, match := range matches {
		result = append(result, match)
	}
	return result
}

// GetWildcardInfo 获取通配符的详细信息，包括序号和统计
func (d *Drain) GetWildcardInfo(template string, index int) (string, int, map[string]int) {
	wildcards := d.IdentifyWildcards(template)

	// 检查索引是否有效
	if index < 0 || index >= len(wildcards) {
		return "", -1, nil
	}

	// 统计每种通配符出现的次数
	wildcardCount := make(map[string]int)
	for _, wc := range wildcards {
		wildcardCount[wc]++
	}

	// 获取当前通配符
	currentWildcard := wildcards[index]

	// 计算当前通配符是第几个该类型的通配符
	currentTypeCount := 0
	for i := 0; i <= index; i++ {
		if wildcards[i] == currentWildcard {
			currentTypeCount++
		}
	}

	return currentWildcard, currentTypeCount, wildcardCount
}

// LogRequest HTTP请求体结构（接收批量日志）
type LogRequest struct {
	Logs []string `json:"logs"` // 日志列表（最多1k条）
}

// LogResponse HTTP响应体结构（返回聚类结果）
type LogResponse struct {
	Code     int           `json:"code"`     // 响应码（0成功，非0失败）
	Message  string        `json:"message"`  // 响应信息
	Clusters []*LogCluster `json:"clusters"` // 聚类结果
}

// 核心修改：自定义JSON编码器，关闭HTML转义
func jsonResponse(w http.ResponseWriter, resp *LogResponse) {
	// 创建JSON编码器，关闭HTML转义（解决<*>被转义为\u003c*\u003e的问题）
	encoder := json.NewEncoder(w)
	encoder.SetEscapeHTML(false) // 关键：关闭HTML特殊字符转义
	encoder.Encode(resp)
}

// 单次处理日志内容，用完释放内存
func (d *Drain) ParseLogResult(req LogRequest, depth int, simth float64, maxChild int, logPatternsMap map[string][]string) []*LogCluster {
	// 创建Drain实例（每次请求新建，保证无状态；或复用实例+Reset）
	drain := NewDrain(
		WithDepth(depth),
		WithSimTh(simth),
		WithMaxChild(maxChild),
		WithRegexes(logPatternsMap),
	)
	defer func() {
		// 处理完成后重置Drain，释放内存（关键！）
		drain.Reset()
	}()

	// 批量聚类日志
	drain.BatchAddLogs(req.Logs)

	// 获取聚类结果并返回
	return drain.GetClusters()
}

func (d *Drain) InitDrain(depth int, simth float64, maxChild int, logPatternsMap map[string][]string, logPatternSort []string) *Drain {
	drain := NewDrain(
		WithDepth(depth),
		WithSimTh(simth),
		WithMaxChild(maxChild),
		WithRegexes(logPatternsMap),
	)
	return drain
}

func (d *Drain) InitDefaultDrain(logPatternsMap map[string][]string, logPatternSort []string) *Drain {
	drain := NewDrain(
		//经验值
		WithDepth(10),
		WithSimTh(0.7),
		WithMaxChild(100),
		WithRegexes(logPatternsMap),
	)
	drain.regexesSortList = logPatternSort
	return drain
}

func (d *Drain) SetRegexes(logPatternsMap map[string][]string) {
	WithRegexes(logPatternsMap)
}
