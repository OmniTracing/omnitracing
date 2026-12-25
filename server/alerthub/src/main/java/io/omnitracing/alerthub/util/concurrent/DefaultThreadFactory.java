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
package io.omnitracing.alerthub.util.concurrent;

import java.util.concurrent.ThreadFactory;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Thread factory that names threads {@code <prefix>-<n>}.
 *
 * <p>Replaces the internal {@code legacy internal DefaultThreadFactory},
 * which existed only to give pooled threads readable names in thread dumps. Thread naming is
 * the whole feature — there is no scheduling, priority or daemon-policy logic to preserve.
 *
 * <p>Threads are created as non-daemon to match the original, so a pool that is never shut
 * down keeps the JVM alive exactly as before. That matters here: {@code
 * AutoCloseIncidentListener} owns a single-thread executor for the service's lifetime, and
 * silently making it a daemon would change shutdown behaviour.
 */
public class DefaultThreadFactory implements ThreadFactory {

    private final String prefix;
    private final AtomicInteger counter = new AtomicInteger(1);

    public DefaultThreadFactory(String prefix) {
        this.prefix = prefix == null ? "thread" : prefix;
    }

    @Override
    public Thread newThread(Runnable r) {
        Thread t = new Thread(r, prefix + "-" + counter.getAndIncrement());
        t.setDaemon(false);
        return t;
    }
}
