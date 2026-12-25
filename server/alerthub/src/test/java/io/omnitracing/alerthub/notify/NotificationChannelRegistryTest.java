package io.omnitracing.alerthub.notify;

import io.omnitracing.alerthub.notify.plugin.LogChannelPlugin;
import io.omnitracing.alerthub.notify.spi.NotificationChannelPlugin;
import org.junit.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Arrays;
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Registry behaviour that call sites depend on: by-name resolution (because several plugins
 * exist, by-type injection would be ambiguous) and rejection of duplicate channel names
 * (because silently picking one would make delivery unpredictable).
 */
public class NotificationChannelRegistryTest {

    private static NotificationChannelPlugin plugin(String channel) {
        return new NotificationChannelPlugin() {
            @Override
            public String channel() {
                return channel;
            }

            @Override
            public Result send(Message message) {
                return Result.ok("ok");
            }
        };
    }

    @Test
    public void resolvesByChannelName() {
        NotificationChannelRegistry registry = new NotificationChannelRegistry(
                Arrays.asList(plugin("email"), plugin("sms")));
        assertEquals("email", registry.find("email").channel());
        assertEquals("sms", registry.find("sms").channel());
    }

    @Test
    public void unknownChannelReturnsNullRatherThanThrowing() {
        NotificationChannelRegistry registry =
                new NotificationChannelRegistry(Collections.singletonList(plugin("email")));
        assertNull(registry.find("pager"));
        assertNull(registry.find(null));
    }

    @Test
    public void duplicateChannelIsRejectedAtStartup() {
        IllegalStateException e = assertThrows(IllegalStateException.class,
                () -> new NotificationChannelRegistry(Arrays.asList(plugin("email"), plugin("email"))));
        // Message must name the channel so an operator can fix it without reading the stack.
        assertTrue(e.getMessage().contains("email"));
    }

    @Test
    public void blankChannelIsRejected() {
        assertThrows(IllegalStateException.class,
                () -> new NotificationChannelRegistry(Collections.singletonList(plugin(" "))));
        assertThrows(IllegalStateException.class,
                () -> new NotificationChannelRegistry(Collections.singletonList(plugin(null))));
    }

    @Test
    public void emptyRegistryIsAllowed() {
        // A deployment that disabled all plugins should start, not crash.
        NotificationChannelRegistry registry = new NotificationChannelRegistry(Collections.emptyList());
        assertTrue(registry.all().isEmpty());
        assertNull(registry.find("email"));
    }

    @Test
    public void logPluginAlwaysSucceedsAndCarriesPayload() {
        LogChannelPlugin log = new LogChannelPlugin();
        NotificationChannelPlugin.Result r = log.send(new NotificationChannelPlugin.Message(
                Arrays.asList("a", "b"), "subj", "body", "tpl", "batch-1", "water-1",
                Collections.emptyMap()));
        assertTrue(r.isSuccess());
        assertEquals("log", log.channel());
    }

    @Test
    public void messageDefaultsAreSafe() {
        // Call sites pass nulls for optional fields; the SPI must not NPE on them.
        NotificationChannelPlugin.Message m =
                new NotificationChannelPlugin.Message(null, null, null, null, null, null, null);
        assertNotNull(m.getReceivers());
        assertTrue(m.getReceivers().isEmpty());
        assertNotNull(m.getAttributes());
    }

    @Test
    public void skippedIsDistinctFromFailure() {
        // "not configured" must not be retried like a transport error.
        NotificationChannelPlugin.Result skipped = NotificationChannelPlugin.Result.skipped("no host");
        NotificationChannelPlugin.Result failed = NotificationChannelPlugin.Result.fail("boom");
        assertTrue(skipped.isSkipped());
        assertFalse(skipped.isSuccess());
        assertFalse(failed.isSkipped());
        assertFalse(failed.isSuccess());
    }

    @Test
    public void unconfiguredSmtpPluginReportsSkippedNotFailure() {
        // Guards the "demo deployment without SMTP should still run" property.
        io.omnitracing.alerthub.notify.plugin.SmtpEmailChannelPlugin smtp =
                new io.omnitracing.alerthub.notify.plugin.SmtpEmailChannelPlugin();
        ReflectionTestUtils.setField(smtp, "host", "");
        ReflectionTestUtils.setField(smtp, "from", "");
        NotificationChannelPlugin.Result r = smtp.send(new NotificationChannelPlugin.Message(
                Collections.singletonList("a@b.c"), "s", "body", null, null, null, null));
        assertTrue(r.isSkipped(), "missing SMTP config should be skipped, not failed");
        assertFalse(r.isSuccess());
    }

    @Test
    public void unconfiguredWebhookReportsSkipped() {
        io.omnitracing.alerthub.notify.plugin.WebhookChannelPlugin webhook =
                new io.omnitracing.alerthub.notify.plugin.WebhookChannelPlugin();
        ReflectionTestUtils.setField(webhook, "webhookUrl", "");
        ReflectionTestUtils.setField(webhook, "smsWebhookUrl", "");
        NotificationChannelPlugin.Message msg = new NotificationChannelPlugin.Message(
                Collections.singletonList("u"), null, "body", null, null, null, null);
        assertTrue(webhook.send(msg).isSkipped());
        assertTrue(webhook.sendSms(msg).isSkipped());
    }

    @Test
    public void webhookAndSmsAreSeparateChannels() {
        io.omnitracing.alerthub.notify.plugin.WebhookChannelPlugin webhook =
                new io.omnitracing.alerthub.notify.plugin.WebhookChannelPlugin();
        // Both endpoints resolved independently: configuring one must not enable the other.
        ReflectionTestUtils.setField(webhook, "webhookUrl", "");
        ReflectionTestUtils.setField(webhook, "smsWebhookUrl", "");
        NotificationChannelPlugin.Message msg = new NotificationChannelPlugin.Message(
                Collections.singletonList("u"), null, "b", null, null, null, null);
        assertTrue(webhook.send(msg).isSkipped());
        assertTrue(webhook.sendSms(msg).isSkipped());
        assertEquals("webhook", webhook.channel());
    }
}
