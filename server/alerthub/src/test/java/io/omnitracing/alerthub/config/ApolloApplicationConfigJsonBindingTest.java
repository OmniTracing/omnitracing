package io.omnitracing.alerthub.config;

import org.junit.Assert;
import org.junit.Test;
import org.springframework.beans.factory.BeanCreationException;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.support.PropertySourcesPlaceholderConfigurer;
import org.springframework.core.env.MapPropertySource;

import java.util.HashMap;
import java.util.Map;

/**
 * Binds the five former {@code @ApolloJsonValue} keys through a real Spring context.
 *
 * <p>Compiling is not evidence here: {@code @Value} on a non-setter method is only honoured
 * because Spring treats annotated methods as injection points, and a mistake (wrong key,
 * missing placeholder default) would leave the map null at runtime with no compile error.
 */
public class ApolloApplicationConfigJsonBindingTest {

    private ApolloApplicationConfig load(Map<String, Object> props) {
        AnnotationConfigApplicationContext ctx = new AnnotationConfigApplicationContext();
        ctx.getEnvironment().getPropertySources().addFirst(new MapPropertySource("test", props));
        ctx.register(PropertySourcesPlaceholderConfigurer.class, ApolloApplicationConfig.class);
        ctx.refresh();
        return ctx.getBean(ApolloApplicationConfig.class);
    }

    @Test
    public void bindsJsonObjectsIntoTypedMaps() {
        Map<String, Object> p = new HashMap<>();
        p.put("robot.id.webhook.url.map", "{\"r1\":\"http://hook/1\"}");
        p.put("security.header.map", "{\"X-A\":\"b\"}");
        p.put("label.values.default.json", "{\"env\":[{\"label\":\"prod\",\"value\":\"prod\"}]}");
        ApolloApplicationConfig c = load(p);

        Assert.assertEquals("http://hook/1", c.getRobotIdWebhookUrlMap().get("r1"));
        Assert.assertEquals("b", c.getSecurityHeaderMap().get("X-A"));
        // Value type must be the POJO, not a LinkedHashMap — this is what SpEL could not do.
        Assert.assertEquals("prod", c.getLabelValueDefaultMap().get("env").get(0).getValue());
    }

    @Test
    public void startsWithZeroConfiguration() {
        // Regression: security.urls and notify.white.user.list had no default, so a fresh
        // deployment without the Apollo dump failed with "Could not resolve placeholder".
        ApolloApplicationConfig c = load(new HashMap<>());
        Assert.assertEquals(java.util.Collections.singletonList("/event/push/alert/webhook"), c.getSecurityUrls());
        Assert.assertTrue(c.getNotifyWhiteUserList().isEmpty());
        Assert.assertTrue(c.getInValidUserList().isEmpty());
    }

    @Test
    public void csvDropsBlankItems() {
        // "".split(",") is [""], which is why SpEL split was replaced.
        Assert.assertTrue(ApolloApplicationConfig.csv("").isEmpty());
        Assert.assertTrue(ApolloApplicationConfig.csv(null).isEmpty());
        Assert.assertEquals(java.util.Arrays.asList("a", "b"), ApolloApplicationConfig.csv(" a, ,b ,"));
    }

    @Test
    public void missingKeysYieldEmptyMapsNotNull() {
        ApolloApplicationConfig c = load(new HashMap<>());
        Assert.assertNotNull(c.getRobotNotifyUrlMap());
        Assert.assertTrue(c.getRobotNotifyUrlMap().isEmpty());
        Assert.assertNotNull(c.getGroupNameMap());
        Assert.assertNotNull(c.getLabelValueDefaultMap());
        Assert.assertNotNull(c.getSecurityHeaderMap());
        Assert.assertNotNull(c.getRobotIdWebhookUrlMap());
    }

    @Test
    public void malformedJsonFailsStartupNamingTheKey() {
        Map<String, Object> p = new HashMap<>();
        p.put("robot.id.webhook.url.map", "{not json");
        try {
            load(p);
            Assert.fail("expected startup failure");
        } catch (BeanCreationException e) {
            Throwable root = e;
            StringBuilder all = new StringBuilder();
            while (root != null) { all.append(root.getMessage()).append('\n'); root = root.getCause(); }
            Assert.assertTrue(all.toString(), all.toString().contains("robot.id.webhook.url.map"));
        }
    }
}
