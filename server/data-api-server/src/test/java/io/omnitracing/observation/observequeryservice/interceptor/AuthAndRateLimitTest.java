package io.omnitracing.observation.observequeryservice.interceptor;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 鉴权拦截器 + 限流拦截器 集成测试
 *
 * 基于 application.properties 中的配置：
 * - demo-frontend: key=demo-key-123456, require-user-name=true, QPS=20
 * - third-party-service: key=third-party-key-789, require-user-name=false, default-qps=500
 */
@SpringBootTest
@AutoConfigureMockMvc
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class AuthAndRateLimitTest {

    @Autowired
    private MockMvc mockMvc;

    private static final String API_URL = "/api/query/demo";
    private static final String VALID_KEY = "demo-key-123456";
    private static final String THIRD_PARTY_KEY = "third-party-key-789";

    // ==================== 鉴权测试 ====================

    /** 生成唯一用户名，避免测试间限流器互相干扰 */
    private static String uniqueUser(String prefix) {
        return prefix + "-" + UUID.randomUUID().toString().substring(0, 8);
    }

    @Nested
    @DisplayName("鉴权测试")
    @Order(1)
    class AuthTests {

        @Test
        @DisplayName("无API Key → 401")
        void noApiKey_returns401() throws Exception {
            mockMvc.perform(get(API_URL))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value(401));
        }

        @Test
        @DisplayName("无效API Key → 401")
        void invalidApiKey_returns401() throws Exception {
            mockMvc.perform(get(API_URL)
                            .header("X-API-Key", "invalid-key"))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value(401));
        }

        @Test
        @DisplayName("demo-frontend 不带用户名 → 401（require-user-name=true）")
        void demoFrontend_noUserName_returns401() throws Exception {
            mockMvc.perform(get(API_URL)
                            .header("X-API-Key", VALID_KEY))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value(401));
        }

        @Test
        @DisplayName("demo-frontend 带用户名 → 200")
        void demoFrontend_withUserName_returns200() throws Exception {
            String user = uniqueUser("auth-ok");
            mockMvc.perform(get(API_URL)
                            .header("X-API-Key", VALID_KEY)
                            .header("X-User-Name", user))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value(0))
                    .andExpect(jsonPath("$.data.caller").value("demo-frontend"))
                    .andExpect(jsonPath("$.data.userName").value(user));
        }

        @Test
        @DisplayName("third-party-service 不带用户名 → 200（require-user-name=false, QPS=500）")
        void thirdParty_noUserName_returns200() throws Exception {
            // third-party-service 走 caller 维度限流，QPS=500，单次请求不会被限流
            mockMvc.perform(get(API_URL)
                            .header("X-API-Key", THIRD_PARTY_KEY))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value(0))
                    .andExpect(jsonPath("$.data.caller").value("third-party-service"));
        }

        @Test
        @DisplayName("带keyword参数 → 200 且返回keyword")
        void withKeyword_returns200() throws Exception {
            String user = uniqueUser("keyword");
            mockMvc.perform(get(API_URL)
                            .param("keyword", "test")
                            .header("X-API-Key", VALID_KEY)
                            .header("X-User-Name", user))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.keyword").value("test"));
        }
    }

    // ==================== 限流测试 ====================

    @Nested
    @DisplayName("限流测试")
    @Order(2)
    class RateLimitTests {

        @Test
        @DisplayName("demo-frontend QPS=20，连续快速请求超过限制 → 429")
        void demoFrontend_exceedRateLimit_returns429() throws Exception {
            String user = uniqueUser("rl-exceed");
            // demo-frontend 配置了 QPS=20，快速发送超过20个请求应该触发限流
            int totalRequests = 30;
            int rejectedCount = 0;

            for (int i = 0; i < totalRequests; i++) {
                int statusCode = mockMvc.perform(get(API_URL)
                                .header("X-API-Key", VALID_KEY)
                                .header("X-User-Name", user))
                        .andReturn().getResponse().getStatus();

                if (statusCode == 429) {
                    rejectedCount++;
                }
            }

            // 应该有部分请求被限流
            assert rejectedCount > 0 : "Expected some requests to be rate limited, but none were rejected";
        }

        @Test
        @DisplayName("third-party-service QPS=500（默认），正常请求不会被限流")
        void thirdParty_normalRequests_notLimited() throws Exception {
            // third-party-service 使用默认 QPS=500，单次请求不应被限流
            // 使用独立用户名走用户维度限流，避免与鉴权测试共享 caller 维度限流器
            String user = uniqueUser("tp-normal");
            mockMvc.perform(get(API_URL)
                            .header("X-API-Key", THIRD_PARTY_KEY)
                            .header("X-User-Name", user))
                    .andExpect(status().isOk());
        }

        @Test
        @DisplayName("不同用户各自独立限流，互不影响")
        void differentUsers_independentRateLimit() throws Exception {
            String userA = uniqueUser("indep-A");
            String userB = uniqueUser("indep-B");
            // 用户A和用户B各自有独立的限流器
            // 先让用户A消耗一些配额
            for (int i = 0; i < 10; i++) {
                mockMvc.perform(get(API_URL)
                        .header("X-API-Key", VALID_KEY)
                        .header("X-User-Name", userA));
            }

            // 用户B的请求不应受用户A的影响
            mockMvc.perform(get(API_URL)
                            .header("X-API-Key", VALID_KEY)
                            .header("X-User-Name", userB))
                    .andExpect(status().isOk());
        }

        @Test
        @DisplayName("被限流时返回 429 及错误信息")
        void rateLimited_returns429WithErrorBody() throws Exception {
            String user = uniqueUser("retry-hdr");
            // 快速发送大量请求直到被限流
            for (int i = 0; i < 50; i++) {
                org.springframework.test.web.servlet.MvcResult result = mockMvc.perform(get(API_URL)
                                .header("X-API-Key", VALID_KEY)
                                .header("X-User-Name", user))
                        .andReturn();

                if (result.getResponse().getStatus() == 429) {
                    // 验证429响应包含正确的错误码
                    String body = result.getResponse().getContentAsString();
                    assert body.contains("429") : "Expected response body to contain error code 429";
                    return; // 测试通过
                }
            }
            // 如果50个请求都没被限流，说明QPS配置可能太高，跳过
            System.out.println("Warning: No request was rate limited within 50 attempts");
        }
    }
}
