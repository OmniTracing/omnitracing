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
package io.omnitracing.alerthub.util.http;

import io.omnitracing.alerthub.util.JsonUtils;
import org.apache.http.HttpEntity;
import org.apache.http.NameValuePair;
import org.apache.http.client.config.RequestConfig;
import org.apache.http.client.methods.CloseableHttpResponse;
import org.apache.http.client.methods.HttpGet;
import org.apache.http.client.methods.HttpPost;
import org.apache.http.client.methods.HttpRequestBase;
import org.apache.http.client.utils.URIBuilder;
import org.apache.http.entity.ContentType;
import org.apache.http.entity.StringEntity;
import org.apache.http.impl.client.CloseableHttpClient;
import org.apache.http.impl.client.HttpClients;
import org.apache.http.message.BasicNameValuePair;
import org.apache.http.util.EntityUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.net.URI;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Minimal fluent HTTP client.
 *
 * <p>Replaces the internal {@code HttpFluentUtil}. The internal class wrapped Apache
 * HttpClient and additionally carried two pieces of infrastructure this project must not
 * depend on: Polaris service discovery ({@code getPolaris}/{@code postPolaris} and the
 * {@code modid}/{@code cmdid} overloads) and L5 addressing ({@code L5Address}). Both are
 * removed. The only way to address a service here is a plain URL, because service
 * discovery in a Kubernetes deployment is DNS.
 *
 * <p>Built on Apache HttpClient 4.5, which is already a direct dependency of this module.
 * Target bytecode is Java 8, so {@code java.net.http} (Java 11+) is not an option.
 *
 * <p>Deliberate behaviour differences from the internal original, all in the direction of
 * failing loudly:
 *
 * <ul>
 *   <li>Non-2xx responses raise {@link HttpCallException}. The original returned the body
 *       regardless of status, so an error page could be handed to a JSON parser and
 *       surface as a confusing parse error far from the real cause.</li>
 *   <li>Transport errors are wrapped with method and URI in the message.</li>
 *   <li>{@code retry(n)} retries only idempotent requests. The original retried POSTs,
 *       which could duplicate an alert dispatch.</li>
 * </ul>
 */
public final class HttpFluentUtil {

    private static final Logger log = LoggerFactory.getLogger(HttpFluentUtil.class);

    private static final int DEFAULT_CONNECT_TIMEOUT_MS = 5000;
    private static final int DEFAULT_READ_TIMEOUT_MS = 10000;

    private HttpFluentUtil() {
    }

    public static FluentClient get(String url) {
        return new FluentClient("GET", url);
    }

    public static FluentClient post(String url) {
        return new FluentClient("POST", url);
    }

    public static FluentClient put(String url) {
        return new FluentClient("PUT", url);
    }

    public static FluentClient delete(String url) {
        return new FluentClient("DELETE", url);
    }

    /**
     * Raised for transport failures and non-2xx responses.
     *
     * <p>Extends {@link IOException} rather than {@link RuntimeException} so the checked
     * contract of the internal original is preserved: call sites already catch
     * {@code IOException} and degrade gracefully. A runtime exception would have bypassed
     * those fallbacks and turned a degraded read into a request failure.
     */
    public static class HttpCallException extends IOException {
        private static final long serialVersionUID = 1L;
        private final int status;

        public HttpCallException(String message, int status, Throwable cause) {
            super(message, cause);
            this.status = status;
        }

        /** HTTP status, or {@code -1} for transport-level failures. */
        public int getStatus() {
            return status;
        }
    }

    /** Chainable request builder. Not thread-safe; create one per call. */
    public static final class FluentClient {

        private final String method;
        private final String url;
        private final Map<String, String> headers = new LinkedHashMap<>();
        private final List<NameValuePair> parameters = new ArrayList<>();
        private String body;
        private ContentType contentType;
        private int readTimeout = DEFAULT_READ_TIMEOUT_MS;
        private int connectTimeout = DEFAULT_CONNECT_TIMEOUT_MS;
        private int retry = 0;

        private FluentClient(String method, String url) {
            this.method = method;
            this.url = url;
        }

        public FluentClient addParameter(String name, String value) {
            parameters.add(new BasicNameValuePair(name, value));
            return this;
        }

        public FluentClient addParameters(Map<String, String> params) {
            if (params != null) {
                for (Map.Entry<String, String> e : params.entrySet()) {
                    addParameter(e.getKey(), e.getValue());
                }
            }
            return this;
        }

        public FluentClient addHeader(String name, String value) {
            headers.put(name, value);
            return this;
        }

        /** Timeout in milliseconds. Non-positive values fall back to the default. */
        public FluentClient readTimeout(int millis) {
            if (millis > 0) {
                this.readTimeout = millis;
            }
            return this;
        }

        /** Timeout in milliseconds. Non-positive values fall back to the default. */
        public FluentClient connectTimeout(int millis) {
            if (millis > 0) {
                this.connectTimeout = millis;
            }
            return this;
        }

        /** Retry count; honoured only for GET (see class javadoc). */
        public FluentClient retry(int times) {
            this.retry = Math.max(0, times);
            return this;
        }

        public FluentClient bodyJson(String payload) {
            this.body = payload;
            this.contentType = ContentType.APPLICATION_JSON;
            return this;
        }

        public FluentClient body(String payload, String mimeType) {
            this.body = payload;
            this.contentType = ContentType.create(mimeType, StandardCharsets.UTF_8);
            return this;
        }

        public FluentClient bodyForm(Map<String, String> params) {
            StringBuilder sb = new StringBuilder();
            if (params != null) {
                for (Map.Entry<String, String> e : params.entrySet()) {
                    if (sb.length() > 0) {
                        sb.append('&');
                    }
                    sb.append(encode(e.getKey())).append('=').append(encode(e.getValue()));
                }
            }
            this.body = sb.toString();
            this.contentType = ContentType.APPLICATION_FORM_URLENCODED;
            return this;
        }

        /**
         * Executes and returns the body as text.
         *
         * <p>Declares {@code IOException} to preserve the internal original's checked-exception
         * contract: several call sites wrap the call in {@code catch (IOException e)} and
         * degrade gracefully (return an empty list, log and continue). Converting that to an
         * unchecked exception would have silently turned those fallbacks into hard failures,
         * so the checked signature is kept even though the implementation could throw
         * unchecked.
         */
        public String asString() throws IOException {
            return execute();
        }

        /**
         * Executes and deserializes the JSON body into {@code type}.
         *
         * @see #asString() for why {@code IOException} is declared
         */
        public <T> T asObject(Class<T> type) throws IOException {
            return JsonUtils.toObject(execute(), type);
        }

        private String execute() throws IOException {
            URI uri = buildUri();
            boolean idempotent = "GET".equals(method);
            int attempts = idempotent ? retry + 1 : 1;
            IOException last = null;
            for (int i = 0; i < attempts; i++) {
                try {
                    return once(uri);
                } catch (IOException e) {
                    last = e;
                    log.warn("{} {} failed (attempt {}/{}): {}", method, uri, i + 1, attempts,
                            e.getMessage());
                }
            }
            throw last;
        }

        private URI buildUri() throws HttpCallException {
            try {
                URIBuilder b = new URIBuilder(url);
                if (!parameters.isEmpty()) {
                    b.addParameters(parameters);
                }
                return b.build();
            } catch (URISyntaxException e) {
                throw new HttpCallException("Invalid URL for " + method + ": " + url, -1, e);
            }
        }

        private String once(URI uri) throws HttpCallException {
            RequestConfig cfg = RequestConfig.custom()
                    .setConnectTimeout(connectTimeout)
                    .setConnectionRequestTimeout(connectTimeout)
                    .setSocketTimeout(readTimeout)
                    .build();

            HttpRequestBase req;
            if ("GET".equals(method)) {
                req = new HttpGet(uri);
            } else if ("POST".equals(method)) {
                HttpPost post = new HttpPost(uri);
                if (body != null) {
                    post.setEntity(new StringEntity(body,
                            contentType == null ? ContentType.TEXT_PLAIN : contentType));
                }
                req = post;
            } else {
                // PUT/DELETE are not used by current call sites; kept so the surface matches
                // the original without pulling in extra request classes.
                throw new HttpCallException(
                        "Method " + method + " is not supported by this client", -1, null);
            }
            req.setConfig(cfg);
            for (Map.Entry<String, String> h : headers.entrySet()) {
                req.setHeader(h.getKey(), h.getValue());
            }

            try (CloseableHttpClient client = HttpClients.createDefault();
                 CloseableHttpResponse resp = client.execute(req)) {
                int status = resp.getStatusLine().getStatusCode();
                HttpEntity entity = resp.getEntity();
                String text = entity == null ? "" : EntityUtils.toString(entity, StandardCharsets.UTF_8);
                if (status < 200 || status >= 300) {
                    throw new HttpCallException(
                            method + " " + uri + " returned HTTP " + status
                                    + (text.isEmpty() ? "" : (": " + abbreviate(text))),
                            status, null);
                }
                return text;
            } catch (HttpCallException e) {
                throw e;
            } catch (IOException e) {
                throw new HttpCallException(method + " " + uri + " failed: " + e.getMessage(), -1, e);
            }
        }

        private static String abbreviate(String text) {
            String oneLine = text.replaceAll("\\s+", " ").trim();
            return oneLine.length() <= 200 ? oneLine : oneLine.substring(0, 200) + "…";
        }

        private static String encode(String s) {
            try {
                return java.net.URLEncoder.encode(s == null ? "" : s, "UTF-8");
            } catch (java.io.UnsupportedEncodingException e) {
                throw new IllegalStateException("UTF-8 must be supported", e);
            }
        }
    }
}
