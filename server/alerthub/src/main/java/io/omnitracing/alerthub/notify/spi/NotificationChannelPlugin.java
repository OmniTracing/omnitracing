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
package io.omnitracing.alerthub.notify.spi;

import java.util.List;
import java.util.Map;

/**
 * Pluggable delivery channel for alert notifications (ADR-0004).
 *
 * <p>Replaces the hardcoded Dubbo facades {@code EmailServiceFacade},
 * {@code SmsServiceFacade} and {@code MopsServiceFacade}, which pointed at an internal
 * messaging gateway. Nothing in this package references an internal host or protocol: a
 * deployment supplies its own transport, either through the built-in defaults (SMTP, generic
 * webhook, log) or by supplying a Spring bean.
 *
 * <p>Design note on shape: the internal gateways were driven by a server-side "template id +
 * content map" pair — the actual message body was rendered by the remote service. That model
 * cannot be reproduced locally, so the SPI takes the rendered {@code content} instead. Call
 * sites already build the content, so this is where rendering moves; the template id becomes
 * {@link Message#getTemplateRef()} for transports that can still use it (e.g. an enterprise
 * SMS gateway that wants its own template id) and is ignored by the defaults.
 */
public interface NotificationChannelPlugin {

    /** Channel identifier; must be unique across plugins and stable across releases. */
    String channel();

    /**
     * Delivers one message.
     *
     * <p>Implementations must not throw: return a failed {@link Result} instead. The alert
     * dispatch loop records per-receiver outcomes and retries; an exception here would abort
     * the remaining receivers.
     */
    Result send(Message message);

    /** Immutable message payload. */
    final class Message {
        private final List<String> receivers;
        private final String subject;
        private final String content;
        private final String templateRef;
        private final String batchId;
        private final String waterId;
        private final Map<String, Object> attributes;

        public Message(List<String> receivers, String subject, String content,
                       String templateRef, String batchId, String waterId,
                       Map<String, Object> attributes) {
            this.receivers = receivers == null ? java.util.Collections.<String>emptyList() : receivers;
            this.subject = subject;
            this.content = content;
            this.templateRef = templateRef;
            this.batchId = batchId;
            this.waterId = waterId;
            this.attributes = attributes == null ? java.util.Collections.<String, Object>emptyMap() : attributes;
        }

        public List<String> getReceivers() {
            return receivers;
        }

        public String getSubject() {
            return subject;
        }

        /** Fully rendered body. */
        public String getContent() {
            return content;
        }

        /** Provider-side template identifier, if the transport has such a notion. */
        public String getTemplateRef() {
            return templateRef;
        }

        public String getBatchId() {
            return batchId;
        }

        /** Idempotency key: repeated sends of the same water id should be deduplicated. */
        public String getWaterId() {
            return waterId;
        }

        public Map<String, Object> getAttributes() {
            return attributes;
        }
    }

    /** Delivery outcome for one message. */
    final class Result {
        private final boolean success;
        private final String detail;
        private final boolean skipped;

        private Result(boolean success, String detail, boolean skipped) {
            this.success = success;
            this.detail = detail;
            this.skipped = skipped;
        }

        public static Result ok(String detail) {
            return new Result(true, detail, false);
        }

        public static Result fail(String detail) {
            return new Result(false, detail, false);
        }

        /**
         * Not configured (e.g. no SMTP host). Distinct from failure: the alert should be
         * recorded as undeliverable rather than retried forever against a missing config.
         */
        public static Result skipped(String detail) {
            return new Result(false, detail, true);
        }

        public boolean isSuccess() {
            return success;
        }

        public boolean isSkipped() {
            return skipped;
        }

        public String getDetail() {
            return detail;
        }
    }
}
