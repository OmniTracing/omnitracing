package sender

import (
	"bytes"
	"encoding/json"
	"github.com/ccfos/nightingale/v6/alert/astats"
	"github.com/ccfos/nightingale/v6/models"
	"github.com/toolkits/pkg/logger"
	"io"
	"net/http"
	"time"
)

func SendWebhooks(webhooks []*models.Webhook, event *models.AlertCurEvent, stats *astats.Stats) {
	logger.Debugf("event_webhook, webhooks: %+v, len : %d", webhooks, len(webhooks))
	for _, conf := range webhooks {
		logger.Debugf("event_webhook, url: %s, is enable: %t", conf.Url, conf.Enable)
		if conf.Url == "" || !conf.Enable {
			continue
		}
		bs, err := json.Marshal(event)
		if err != nil {
			continue
		}

		bf := bytes.NewBuffer(bs)

		url := conf.Url

		req, err := http.NewRequest("POST", url, bf)
		if err != nil {
			logger.Warning("alertingWebhook failed to new request", err)
			continue
		}

		req.Header.Set("Content-Type", "application/json")
		//if conf.BasicAuthUser != "" && conf.BasicAuthPass != "" {
		//	req.SetBasicAuth(conf.BasicAuthUser, conf.BasicAuthPass)
		//}

		if len(conf.Headers) > 0 && len(conf.Headers)%2 == 0 {
			for i := 0; i < len(conf.Headers); i += 2 {
				if conf.Headers[i] == "host" {
					req.Host = conf.Headers[i+1]
					continue
				}
				req.Header.Set(conf.Headers[i], conf.Headers[i+1])
			}
		}

		// todo add skip verify
		client := http.Client{
			Timeout: time.Duration(conf.Timeout) * time.Second,
		}

		stats.AlertNotifyTotal.WithLabelValues("webhook").Inc()
		var resp *http.Response
		retries := 0
		maxRetries := 3 // 最大重试次数
		for {
			retries++
			resp, err = client.Do(req)
			if err != nil {
				stats.AlertNotifyErrorTotal.WithLabelValues("webhook").Inc()
				logger.Errorf("event_webhook_fail, ruleId: [%d], eventId: [%d], url: [%s],  L5url: [%s], error: [%s]，重试次数：%d/%d", event.RuleId, event.Id, conf.Url, url, err, retries, maxRetries)
				// 处理错误和重试逻辑
				if retries >= maxRetries {
					logger.Errorf("max error loop event_webhook_fail, ruleId: [%d], eventId: [%d], url: [%s],  L5url: [%s], error: [%s]", event.RuleId, event.Id, conf.Url, url, err)
					break
				}
				continue
			}
			var body []byte
			if resp.Body != nil {
				defer resp.Body.Close()
				body, _ = io.ReadAll(resp.Body)
			}
			logger.Debugf("event_webhook_succ, url: %s, L5url: %s, response code: %d, body: %s", conf.Url, url, resp.StatusCode, string(body))
			// 跳出循环
			break
		}
	}
}
