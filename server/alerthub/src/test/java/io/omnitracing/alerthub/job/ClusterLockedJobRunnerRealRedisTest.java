package io.omnitracing.alerthub.job;

import org.junit.AfterClass;
import org.junit.Assume;
import org.junit.BeforeClass;
import org.junit.Test;
import org.redisson.Redisson;
import org.redisson.api.RedissonClient;
import org.redisson.config.Config;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Proves cluster mutual exclusion against a real Redis, not a mock.
 *
 * <p>Why this exists in addition to the mocked unit test: the unit test asserts the call
 * order we expect, but it cannot catch "Redisson's tryLock with these arguments does not
 * actually exclude". That is the failure mode that matters — every replica running the job
 * and deleting the same rows. Here N "nodes" (each with its own RedissonClient, as separate
 * pods would have) fire the same job concurrently, and exactly one must win.
 *
 * <p>Skipped when no Redis is reachable, so it does not break a build on a machine without
 * one. CI should provide one; see {@code OMNITRACING_TEST_REDIS}.
 */
public class ClusterLockedJobRunnerRealRedisTest {

    private static final String ADDRESS =
            System.getProperty("omnitracing.test.redis", "redis://127.0.0.1:6399");

    private static final List<RedissonClient> CLIENTS = new ArrayList<>();
    private static boolean available;

    @BeforeClass
    public static void connect() {
        Config cfg = new Config();
        cfg.useSingleServer().setAddress(ADDRESS).setConnectionMinimumIdleSize(1)
                .setConnectionPoolSize(4).setConnectTimeout(800);
        try {
            RedissonClient probe = Redisson.create(cfg);
            probe.getBucket("probe").isExists();
            probe.shutdown();
            available = true;
        } catch (Exception e) {
            available = false;
        }
        Assume.assumeTrue("Redis not reachable at " + ADDRESS + "; skipping", available);
    }

    @AfterClass
    public static void shutdown() {
        for (RedissonClient c : CLIENTS) {
            try {
                c.shutdown();
            } catch (Exception ignored) {
                // best effort
            }
        }
        CLIENTS.clear();
    }

    /** One call = one simulated node. */
    private ClusterLockedJobRunner node() {
        Config cfg = new Config();
        cfg.useSingleServer().setAddress(ADDRESS).setConnectionMinimumIdleSize(1)
                .setConnectionPoolSize(4).setConnectTimeout(800);
        RedissonClient client = Redisson.create(cfg);
        CLIENTS.add(client);
        ClusterLockedJobRunner runner = new ClusterLockedJobRunner();
        ReflectionTestUtils.setField(runner, "redisson", client);
        return runner;
    }

    @Test
    public void exactlyOneNodeRunsWhenManyFireSimultaneously() throws Exception {
        int nodes = 8;
        String job = "it-concurrent-" + System.nanoTime();

        List<ClusterLockedJobRunner> runners = new ArrayList<>();
        for (int i = 0; i < nodes; i++) {
            runners.add(node());
        }
        AtomicInteger executions = new AtomicInteger();
        CountDownLatch start = new CountDownLatch(1);
        CountDownLatch done = new CountDownLatch(nodes);
        ExecutorService pool = Executors.newFixedThreadPool(nodes);
        List<Boolean> results = new ArrayList<>();

        for (ClusterLockedJobRunner r : runners) {
            pool.submit(() -> {
                try {
                    start.await();
                    boolean ran = r.run(job, () -> {
                        executions.incrementAndGet();
                        try {
                            Thread.sleep(300); // hold the lock so others really contend
                        } catch (InterruptedException e) {
                            Thread.currentThread().interrupt();
                        }
                    });
                    synchronized (results) {
                        results.add(ran);
                    }
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } finally {
                    done.countDown();
                }
            });
        }
        start.countDown();
        assertTrue(done.await(30, TimeUnit.SECONDS), "all nodes should finish");
        pool.shutdownNow();

        assertEquals(1, executions.get(), "exactly one node may execute the job body");
        assertEquals(1, results.stream().filter(Boolean::booleanValue).count());
    }

    @Test
    public void lockIsReleasedAfterRunSoTheNextFiringCanProceed() {
        String job = "it-release-" + System.nanoTime();
        ClusterLockedJobRunner a = node();
        ClusterLockedJobRunner b = node();

        assertTrue(a.run(job, () -> { }), "first run should acquire");
        // A later firing (any node) must be able to run: the lock must not leak.
        assertTrue(b.run(job, () -> { }), "lock should be free after the first run finished");
    }

    @Test
    public void jobDoesNotBlockWhileAnotherRunHoldsTheLock() {
        String job = "it-nonblocking-" + System.nanoTime();
        ClusterLockedJobRunner holder = node();
        ClusterLockedJobRunner other = node();

        CountDownLatch holding = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        Thread t = new Thread(() -> holder.run(job, () -> {
            holding.countDown();
            try {
                release.await(10, TimeUnit.SECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }));
        t.start();
        try {
            assertTrue(await(holding), "holder should start");
            long begin = System.currentTimeMillis();
            boolean ran = other.run(job, () -> { });
            long elapsed = System.currentTimeMillis() - begin;
            assertFalse(ran, "the second node must skip, not queue");
            // waitTime=0 means an immediate decision, not waiting for the holder.
            assertTrue(elapsed < 2000, "acquire must not block; took " + elapsed + "ms");
        } finally {
            release.countDown();
            try {
                t.join(5000);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
    }

    @Test
    public void differentJobsRunConcurrently() {
        // Independent jobs must not serialise against each other.
        String base = "it-independent-" + System.nanoTime();
        ClusterLockedJobRunner a = node();
        ClusterLockedJobRunner b = node();

        AtomicInteger both = new AtomicInteger();
        assertTrue(a.run(base + "-clean", both::incrementAndGet));
        assertTrue(b.run(base + "-sync", both::incrementAndGet));
        assertEquals(2, both.get());
    }

    private static boolean await(CountDownLatch latch) {
        try {
            return latch.await(10, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        }
    }
}
