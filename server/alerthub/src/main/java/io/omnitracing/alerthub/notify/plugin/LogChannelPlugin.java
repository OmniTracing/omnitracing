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
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * Writes notifications to the log (ADR-0004 default plugin).
 *
 * <p>Exists so a fresh installation can exercise the whole alert pipeline — dispatch,
 * templating, retry, audit — with no external service at all. Without it, "run the demo and
 * see an alert" requires configuring a real mail or webhook endpoint first.
 *
 * <p>Always succeeds: it has nothing to fail against. It is not registered as the handler for
 * the email/sms channels, so it never shadows a real transport.
 */
@Component
@Slf4j
public class LogChannelPlugin implements NotificationChannelPlugin {

    public static final String CHANNEL = "log";

    @Override
    public String channel() {
        return CHANNEL;
    }

    @Override
    public Result send(Message message) {
        log.info("[notify:log] receivers={} subject={} batchId={} waterId={} content={}",
                message.getReceivers(), message.getSubject(), message.getBatchId(),
                message.getWaterId(), message.getContent());
        return Result.ok("written to log");
    }
}
