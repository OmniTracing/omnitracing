package web

import (
	"github.com/gin-gonic/gin"
	"net/http"
)

// 定义统一的响应结构体
type ApiResponse struct {
	Code int         `json:"code"` // 状态码
	Msg  string      `json:"msg"`  // 提示信息
	Data interface{} `json:"data"` // 返回数据
}

// 构建响应对象
func buildResponse(code int, msg string, data interface{}) ApiResponse {
	if data == nil {
		data = []interface{}{}
	}
	return ApiResponse{
		Code: code,
		Msg:  msg,
		Data: data,
	}
}

// 失败响应
func Fail(c *gin.Context, err string) {
	resp := buildResponse(-1, err, nil)
	c.JSON(http.StatusOK, resp)
}

// 成功响应
func Success(c *gin.Context, data interface{}) {
	resp := buildResponse(0, "success", data)
	c.JSON(http.StatusOK, resp)
}
