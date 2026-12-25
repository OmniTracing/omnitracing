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
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.mail.Session;
import javax.mail.Transport;
import javax.mail.internet.InternetAddress;
import javax.mail.internet.MimeMessage;
import java.util.Properties;

/**
 * SMTP delivery for the email channel (ADR-0004 default plugin).
 *
 * <p>Replaces {@code EmailServiceFacade#sendTemplateMail}, which asked an internal gateway to
 * render and send using a server-side template id. Here the body is already rendered by the
 * caller, so only transport is needed — standard SMTP, no vendor SDK.
 *
 * <p>{@code mail.smtp.auth} is enabled only when both a username and password are
 * configured, so a relay that accepts unauthenticated mail on the internal network works
 * without dummy credentials.
 *
 * <p>Unconfigured SMTP yields {@link Result#skipped}: a deployment that does not want email
 * should not have every alert retried against a missing host.
 */
@Component
@Slf4j
public class SmtpEmailChannelPlugin implements NotificationChannelPlugin {

    public static final String CHANNEL = "email";

    @Value("${omnitracing.notify.email.host:}")
    private String host;

    @Value("${omnitracing.notify.email.port:25}")
    private int port;

    @Value("${omnitracing.notify.email.username:}")
    private String username;

    @Value("${omnitracing.notify.email.password:}")
    private String password;

    @Value("${omnitracing.notify.email.from:}")
    private String from;

    @Value("${omnitracing.notify.email.starttls:false}")
    private boolean starttls;

    @Value("${omnitracing.notify.email.ssl:false}")
    private boolean ssl;

    @Value("${omnitracing.notify.email.connect-timeout-ms:5000}")
    private int connectTimeoutMs;

    @Override
    public String channel() {
        return CHANNEL;
    }

    @Override
    public Result send(Message message) {
        if (StringUtils.isBlank(host) || StringUtils.isBlank(from)) {
            return Result.skipped("email channel not configured (host/from empty)");
        }
        if (message.getReceivers().isEmpty()) {
            return Result.fail("no email receiver");
        }

        try {
            Session session = Session.getInstance(properties(), null);
            MimeMessage mime = new MimeMessage(session);
            mime.setFrom(new InternetAddress(from));
            for (String to : message.getReceivers()) {
                // Fully qualified: this class's own method parameter is also named Message
                // (the SPI payload), which shadows javax.mail.Message.
                mime.addRecipient(javax.mail.Message.RecipientType.TO, new InternetAddress(to));
            }
            if (StringUtils.isNotBlank(message.getSubject())) {
                mime.setSubject(message.getSubject(), "UTF-8");
            }
            // HTML because alert bodies are rendered from templates that contain markup.
            mime.setContent(message.getContent() == null ? "" : message.getContent(),
                    "text/html; charset=UTF-8");

            if (StringUtils.isNotBlank(username) && StringUtils.isNotBlank(password)) {
                // Transport.send(Message) ignores username/password properties, so an
                // authenticated relay needs an explicit connect/login.
                sendAuthenticated(mime);
            } else {
                Transport.send(mime);
            }
            return Result.ok("sent to " + message.getReceivers().size() + " recipient(s)");
        } catch (Exception e) {
            log.error("[notify:email] send failed, receivers={}", message.getReceivers(), e);
            return Result.fail("smtp send failed: " + e.getMessage());
        }
    }

    private Properties properties() {
        Properties p = new Properties();
        p.put("mail.smtp.host", host);
        p.put("mail.smtp.port", String.valueOf(port));
        p.put("mail.smtp.connectiontimeout", String.valueOf(connectTimeoutMs));
        p.put("mail.smtp.timeout", String.valueOf(connectTimeoutMs));
        p.put("mail.smtp.starttls.enable", String.valueOf(starttls));
        p.put("mail.smtp.ssl.enable", String.valueOf(ssl));
        boolean auth = StringUtils.isNotBlank(username) && StringUtils.isNotBlank(password);
        p.put("mail.smtp.auth", String.valueOf(auth));
        if (auth) {
            // Authenticator is supplied via a session-scoped callback in Transport.send(url,...)
            // form; with Session.getInstance we must authenticate explicitly, which
            // Transport.send does not do. Hence the property pair below plus the override in
            // send() above when auth is on.
            p.put("mail.smtp.user", username);
        }
        return p;
    }

    /**
     * Separate authenticated transport path.
     *
     * <p>{@code Transport.send(Message)} ignores the username/password properties, so an
     * authenticated relay needs an explicit connect/login. Kept as its own method to make the
     * distinction obvious rather than hiding it in a branch.
     */
    private void sendAuthenticated(MimeMessage mime) throws Exception {
        try (Transport transport = Session.getInstance(properties(), null).getTransport("smtp")) {
            transport.connect(host, port, username, password);
            transport.sendMessage(mime, mime.getAllRecipients());
        }
    }
}
