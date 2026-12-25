/*
 * Copyright 2026 The OmniTracing Authors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package io.omnitracing.alerthub.notify.plugin;

import io.omnitracing.alerthub.notify.spi.NotificationChannelPlugin;
import io.omnitracing.alerthub.util.JsonUtils;
import io.omnitracing.alerthub.util.http.HttpFluentUtil;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Generic HTTP webhook channel — covers WeCom, Feishu, DingTalk, Slack and Discord bots
 * (ADR-0004 default plugin).
 *
 * <p>Replaces {@code MopsServiceFacade#sendMessage} (an internal MOPS gateway) for the
 * "WeCom application message" channel, and {@code SmsServiceFacade#sendTemplateMessage} for
 * deployments that front SMS with their own gateway. Both were "post a message somewhere with
 * these fields"; the difference was the vendor's endpoint and envelope.
 *
 * <p>Envelope choice: a neutral {@code {msgtype, text}} body with the rendered content, which
 * WeCom/Feishu bot endpoints accept directly. Vendors needing a different envelope should
 * register their own plugin rather than being special-cased here — that is the point of the
 * SPI.
 */
@Component
@Slf4j
public class WebhookChannelPlugin implements NotificationChannelPlugin {

    /** Channel name also used by the SMS path, which in practice targets a gateway. */
    public static final String CHANNEL_WEBHOOK = "webhook";
    public static final String CHANNEL_SMS = "sms";

    @Value("${omnitracing.notify.webhook.url:}")
    private String webhookUrl;

    @Value("${omnitracing.notify.webhook.sms-url:}")
    private String smsWebhookUrl;

    @Value("${omnitracing.notify.webhook.read-timeout-ms:5000}")
    private int readTimeoutMs;

    @Override
    public String channel() {
        return CHANNEL_WEBHOOK;
    }

    @Override
    public Result send(Message message) {
        return post(webhookUrl, message, CHANNEL_WEBHOOK);
    }

    /**
     * SMS via a deployment-supplied gateway.
     *
     * <p>Not a separate plugin class because the transport is identical; only the endpoint
     * differs. Kept as an explicit method so the channel name in logs still distinguishes
     * "sms" from "webhook".
     */
    public Result sendSms(Message message) {
        return post(smsWebhookUrl, message, CHANNEL_SMS);
    }

    private Result post(String url, Message message, String channelName) {
        if (StringUtils.isBlank(url)) {
            return Result.skipped(channelName + " channel not configured");
        }
        if (message.getReceivers().isEmpty()) {
            return Result.fail("no receiver for " + channelName);
        }
        try {
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("msgtype", "text");
            Map<String, Object> text = new LinkedHashMap<>();
            text.put("content", message.getContent());
            payload.put("text", text);
            // Kept for gateways that want correlation; ignored by bot endpoints.
            payload.put("receivers", message.getReceivers());
            if (StringUtils.isNotBlank(message.getBatchId())) {
                payload.put("batchId", message.getBatchId());
            }

            String resp = HttpFluentUtil.post(url)
                    .readTimeout(readTimeoutMs)
                    .bodyJson(JsonUtils.toString(payload))
                    .asString();
            return Result.ok("webhook responded: " + abbreviate(resp));
        } catch (Exception e) {
            log.error("[notify:{}] post failed, url={}", channelName, url, e);
            return Result.fail(channelName + " post failed: " + e.getMessage());
        }
    }

    private static String abbreviate(String s) {
        if (s == null) {
            return "";
        }
        return s.length() <= 120 ? s : s.substring(0, 120) + "...";
    }
}
