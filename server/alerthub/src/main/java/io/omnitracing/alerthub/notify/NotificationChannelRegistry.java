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
package io.omnitracing.alerthub.notify;

import io.omnitracing.alerthub.notify.spi.NotificationChannelPlugin;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Resolves a channel name to the plugin that handles it.
 *
 * <p>Plugins are discovered from the Spring container: any bean implementing
 * {@link NotificationChannelPlugin} is picked up, so an enterprise can add SMS or voice by
 * shipping one {@code @Component} — no changes here (ADR-0004).
 *
 * <p>Duplicate channel names are a configuration error and are rejected at startup rather
 * than silently resolved by bean ordering: two plugins claiming "email" means an operator
 * cannot predict which transport sends the alert.
 */
@Component
@Slf4j
public class NotificationChannelRegistry {

    private final Map<String, NotificationChannelPlugin> byChannel;

    @Autowired
    public NotificationChannelRegistry(List<NotificationChannelPlugin> plugins) {
        Map<String, NotificationChannelPlugin> map = new LinkedHashMap<>();
        for (NotificationChannelPlugin plugin : plugins) {
            String channel = plugin.channel();
            if (channel == null || channel.trim().isEmpty()) {
                throw new IllegalStateException(
                        "NotificationChannelPlugin " + plugin.getClass().getName()
                                + " returned a blank channel()");
            }
            NotificationChannelPlugin previous = map.put(channel, plugin);
            if (previous != null) {
                throw new IllegalStateException("Duplicate notification channel '" + channel
                        + "' declared by " + previous.getClass().getName() + " and "
                        + plugin.getClass().getName()
                        + "; remove one or rename the custom plugin's channel()");
            }
        }
        this.byChannel = Collections.unmodifiableMap(map);
        log.info("[notify] registered channels: {}", byChannel.keySet());
    }

    /** Returns the plugin for {@code channel}, or null when nobody registered it. */
    public NotificationChannelPlugin find(String channel) {
        return channel == null ? null : byChannel.get(channel);
    }

    public Map<String, NotificationChannelPlugin> all() {
        return byChannel;
    }
}
