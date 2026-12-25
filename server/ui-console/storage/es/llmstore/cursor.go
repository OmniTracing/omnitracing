package llmstore

import (
	"encoding/base64"
	"errors"
	"fmt"
	"strconv"
	"strings"
)

// Cursor 定位会话检索结果中的一个位置：会话 start_time（微秒）+ 会话 id。
// 对外以不透明的 base64 字符串传递。
type Cursor struct {
	StartUs        int64
	ConversationID string
}

var errMalformedCursor = errors.New("malformed cursor")

// Encode 将游标编码为 base64("<start_us>:<conversation_id>")。
func (c Cursor) Encode() string {
	return base64.StdEncoding.EncodeToString([]byte(fmt.Sprintf("%d:%s", c.StartUs, c.ConversationID)))
}

// DecodeCursor 解析游标；空字符串表示从头开始，返回 nil。
func DecodeCursor(s string) (*Cursor, error) {
	if s == "" {
		return nil, nil
	}
	raw, err := base64.StdEncoding.DecodeString(s)
	if err != nil {
		return nil, fmt.Errorf("%w: %v", errMalformedCursor, err)
	}
	parts := strings.SplitN(string(raw), ":", 2)
	if len(parts) != 2 || parts[1] == "" {
		return nil, errMalformedCursor
	}
	start, err := strconv.ParseInt(parts[0], 10, 64)
	if err != nil {
		return nil, fmt.Errorf("%w: %v", errMalformedCursor, err)
	}
	return &Cursor{StartUs: start, ConversationID: parts[1]}, nil
}
