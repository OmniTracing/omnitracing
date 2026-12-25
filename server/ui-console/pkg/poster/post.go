package poster

import (
	"bytes"
	"encoding/json"
	"fmt"
	"io"
	"math/rand"
	"net/http"
	urlUtil "net/url"
	"time"

	"github.com/ccfos/nightingale/v6/conf"
	"github.com/ccfos/nightingale/v6/pkg/ctx"
	"github.com/toolkits/pkg/logger"
)

type DataResponse[T any] struct {
	Dat T      `json:"dat"`
	Err string `json:"err"`
}

func GetByUrls[T any](ctx *ctx.Context, path string) (T, error) {
	var err error
	addrs := ctx.CenterApi.Addrs

	rand.Shuffle(len(addrs), func(i, j int) { addrs[i], addrs[j] = addrs[j], addrs[i] })
	for _, addr := range addrs {
		url := fmt.Sprintf("%s%s", addr, path)
		dat, e := GetByUrl[T](url, ctx.CenterApi)
		if e != nil {
			err = e
			logger.Warningf("failed to get data from center, url: %s, err: %v", url, err)
			continue
		}
		return dat, nil
	}

	var dat T
	err = fmt.Errorf("failed to get data from center, path= %s, ctx.CenterApi.Addrs= %v", path, addrs)
	return dat, err
}

func GetByUrl[T any](url string, cfg conf.CenterApi) (T, error) {
	var dat T
	req, err := http.NewRequest("GET", url, nil)
	if err != nil {
		return dat, fmt.Errorf("failed to create request: %w", err)
	}
	if len(cfg.BasicAuthUser) > 0 {
		req.SetBasicAuth(cfg.BasicAuthUser, cfg.BasicAuthPass)
	}
	timeout := cfg.Timeout
	if timeout < 1 {
		timeout = 5000
	}
	client := &http.Client{Timeout: time.Duration(timeout) * time.Millisecond}
	resp, err := client.Do(req)
	if err != nil {
		return dat, fmt.Errorf("failed to fetch from url: %w", err)
	}
	defer resp.Body.Close()

	if resp.StatusCode != http.StatusOK {
		return dat, fmt.Errorf("unexpected status code: %d", resp.StatusCode)
	}
	body, err := io.ReadAll(resp.Body)
	if err != nil {
		return dat, fmt.Errorf("failed to read response body: %w", err)
	}
	var dataResp DataResponse[T]
	if err = json.Unmarshal(body, &dataResp); err != nil {
		return dat, fmt.Errorf("failed to decode response: %w", err)
	}
	if dataResp.Err != "" {
		return dat, fmt.Errorf("error from server: %s", dataResp.Err)
	}
	return dataResp.Dat, nil
}

func PostByUrls(ctx *ctx.Context, path string, v interface{}) (err error) {
	addrs := ctx.CenterApi.Addrs
	rand.Shuffle(len(addrs), func(i, j int) { addrs[i], addrs[j] = addrs[j], addrs[i] })
	for _, addr := range addrs {
		_, err = PostByUrl[interface{}](fmt.Sprintf("%s%s", addr, path), ctx.CenterApi, v)
		if err == nil {
			return
		}
	}
	if len(addrs) < 1 {
		err = fmt.Errorf("submission of the POST request from the center has failed, path=%s, addrs=%v", path, addrs)
	}
	return
}

func PostByUrlsWithResp[T any](ctx *ctx.Context, path string, v interface{}) (t T, err error) {
	addrs := ctx.CenterApi.Addrs
	if len(addrs) < 1 {
		err = fmt.Errorf("submission of the POST request from the center has failed, path=%s, addrs=%v", path, addrs)
		return
	}
	rand.Shuffle(len(addrs), func(i, j int) { addrs[i], addrs[j] = addrs[j], addrs[i] })
	for _, addr := range addrs {
		t, err = PostByUrl[T](fmt.Sprintf("%s%s", addr, path), ctx.CenterApi, v)
		if err == nil {
			break
		}
	}
	return
}

func PostByUrl[T any](url string, cfg conf.CenterApi, v interface{}) (t T, err error) {
	bs, err := json.Marshal(v)
	if err != nil {
		return
	}
	timeout := cfg.Timeout
	if timeout < 1 {
		timeout = 5000
	}
	client := http.Client{Timeout: time.Duration(timeout) * time.Millisecond}
	req, err := http.NewRequest("POST", url, bytes.NewBuffer(bs))
	if err != nil {
		return t, fmt.Errorf("failed to create request %q: %w", url, err)
	}
	req.Header.Set("Content-Type", "application/json")
	if len(cfg.BasicAuthUser) > 0 {
		req.SetBasicAuth(cfg.BasicAuthUser, cfg.BasicAuthPass)
	}
	resp, err := client.Do(req)
	if err != nil {
		return t, fmt.Errorf("failed to fetch from url: %w", err)
	}
	defer resp.Body.Close()

	if resp.StatusCode != http.StatusOK {
		return t, fmt.Errorf("unexpected status code: %d", resp.StatusCode)
	}
	body, err := io.ReadAll(resp.Body)
	if err != nil {
		return t, fmt.Errorf("failed to read response body: %w", err)
	}
	var dataResp DataResponse[T]
	if err = json.Unmarshal(body, &dataResp); err != nil {
		return t, fmt.Errorf("failed to decode response: %w", err)
	}
	if dataResp.Err != "" {
		return t, fmt.Errorf("error from server: %s", dataResp.Err)
	}
	return dataResp.Dat, nil
}

func newProxyHTTPClient(timeout time.Duration, proxyURL string) http.Client {
	client := http.Client{Timeout: timeout}
	if proxyURL != "" {
		if parsed, err := urlUtil.Parse(proxyURL); err == nil && parsed.Host != "" {
			client.Transport = &http.Transport{Proxy: http.ProxyURL(parsed)}
		}
	}
	return client
}

func doPostWithRetry(client http.Client, url string, body []byte, retries int) (*http.Response, error) {
	req, err := http.NewRequest("POST", url, bytes.NewBuffer(body))
	if err != nil {
		return nil, err
	}
	req.Header.Set("Content-Type", "application/json")
	attempts := 1
	if retries > 0 {
		attempts = retries
	}
	var resp *http.Response
	for i := 0; i < attempts; i++ {
		resp, err = client.Do(req)
		if err == nil {
			return resp, nil
		}
		logger.Warningf("failed to curl %s error: %s", url, err)
		if i+1 < attempts {
			time.Sleep(200 * time.Millisecond)
		}
	}
	return nil, err
}

func PostJSON(url string, timeout time.Duration, v interface{}, proxyURL string, retries ...int) (response []byte, code int, err error) {
	bs, err := json.Marshal(v)
	if err != nil {
		return
	}
	retryCount := 1
	if len(retries) > 0 {
		retryCount = retries[0]
	}
	resp, err := doPostWithRetry(newProxyHTTPClient(timeout, proxyURL), url, bs, retryCount)
	if err != nil {
		return
	}
	code = resp.StatusCode
	if resp.Body != nil {
		defer resp.Body.Close()
		response, err = io.ReadAll(resp.Body)
	}
	return
}
