package io.omnitracing.alerthub.job;

import org.junit.Before;
import org.junit.Test;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * Pins the cluster-wide mutual exclusion that replaced xxl-job's single-dispatcher behaviour.
 *
 * <p>This is safety-critical in the "does nothing" direction: if acquisition returns true
 * spuriously, every replica runs the job and rows get deleted twice / messages published
 * twice. So the tests assert both that the winner runs and that a loser does <em>not</em>.
 */
public class ClusterLockedJobRunnerTest {

    private RedissonClient redisson;
    private RLock lock;
    private ClusterLockedJobRunner runner;

    @Before
    public void setUp() {
        redisson = mock(RedissonClient.class);
        lock = mock(RLock.class);
        when(redisson.getLock(anyString())).thenReturn(lock);
        runner = new ClusterLockedJobRunner();
        ReflectionTestUtils.setField(runner, "redisson", redisson);
    }

    @Test
    public void winnerRunsBodyAndReleasesLock() throws InterruptedException {
        when(lock.tryLock(0, -1, TimeUnit.SECONDS)).thenReturn(true);
        when(lock.isHeldByCurrentThread()).thenReturn(true);

        AtomicInteger runs = new AtomicInteger();
        boolean ran = runner.run("job-a", runs::incrementAndGet);

        assertTrue(ran);
        assertEquals(1, runs.get());
        verify(redisson).getLock(ClusterLockedJobRunner.LOCK_PREFIX + "job-a");
        verify(lock).unlock();
    }

    @Test
    public void loserSkipsBodyAndNeverUnlocks() throws InterruptedException {
        // Another node holds the lock.
        when(lock.tryLock(0, -1, TimeUnit.SECONDS)).thenReturn(false);

        AtomicInteger runs = new AtomicInteger();
        boolean ran = runner.run("job-a", runs::incrementAndGet);

        assertFalse(ran);
        assertEquals(0, runs.get(), "a node that lost the lock must not execute the body");
        // Unlocking a lock we never held would release the winner's lock.
        verify(lock, never()).unlock();
        verify(lock, never()).forceUnlock();
    }

    @Test
    public void usesZeroWaitAndWatchdogLease() throws InterruptedException {
        when(lock.tryLock(anyLong(), anyLong(), any(TimeUnit.class))).thenReturn(true);
        when(lock.isHeldByCurrentThread()).thenReturn(true);

        runner.run("job-a", () -> { });

        // waitTime=0 so a node does not queue behind another node's run;
        // leaseTime=-1 so Redisson's watchdog renews the lock for the whole run.
        verify(lock).tryLock(0, -1, TimeUnit.SECONDS);
    }

    @Test
    public void bodyExceptionIsContainedAndLockStillReleased() throws InterruptedException {
        when(lock.tryLock(0, -1, TimeUnit.SECONDS)).thenReturn(true);
        when(lock.isHeldByCurrentThread()).thenReturn(true);

        boolean ran = runner.run("job-a", () -> {
            throw new IllegalStateException("boom");
        });

        assertFalse(ran);
        verify(lock).unlock();
    }

    @Test
    public void redisFailureSkipsRunRatherThanRunningUnlocked() throws InterruptedException {
        // If the lock cannot even be created/acquired, running unprotected is the worse
        // outcome (duplicate destructive work), so the job must be skipped.
        when(lock.tryLock(0, -1, TimeUnit.SECONDS)).thenThrow(new RuntimeException("redis down"));

        AtomicInteger runs = new AtomicInteger();
        boolean ran = runner.run("job-a", runs::incrementAndGet);

        assertFalse(ran);
        assertEquals(0, runs.get());
    }

    @Test
    public void getLockFailureSkipsRun() {
        when(redisson.getLock(anyString())).thenThrow(new RuntimeException("no connection"));

        AtomicInteger runs = new AtomicInteger();
        assertFalse(runner.run("job-a", runs::incrementAndGet));
        assertEquals(0, runs.get());
    }

    @Test
    public void interruptedAcquireRestoresInterruptFlagAndSkips() throws InterruptedException {
        when(lock.tryLock(0, -1, TimeUnit.SECONDS)).thenThrow(new InterruptedException());

        AtomicInteger runs = new AtomicInteger();
        assertFalse(runner.run("job-a", runs::incrementAndGet));
        assertEquals(0, runs.get());
        assertTrue(Thread.currentThread().isInterrupted(), "interrupt status must be preserved");
        Thread.interrupted(); // clear for other tests
    }

    @Test
    public void doesNotForceUnlockWhenLockAlreadyLapsed() throws InterruptedException {
        // Watchdog may have dropped the lock if the JVM stalled longer than the lease.
        when(lock.tryLock(0, -1, TimeUnit.SECONDS)).thenReturn(true);
        when(lock.isHeldByCurrentThread()).thenReturn(false);

        runner.run("job-a", () -> { });

        verify(lock, never()).unlock();
        verify(lock, never()).forceUnlock();
    }

    @Test
    public void lockKeyIsNamespacedAndStable() throws InterruptedException {
        when(lock.tryLock(0, -1, TimeUnit.SECONDS)).thenReturn(true);
        when(lock.isHeldByCurrentThread()).thenReturn(true);

        runner.run("history-data-clean", () -> { });
        runner.run("history-data-sync", () -> { });

        verify(redisson).getLock("alerthub:job:lock:history-data-clean");
        verify(redisson).getLock("alerthub:job:lock:history-data-sync");
    }

    @Test
    public void distinctJobsUseDistinctLocks() throws InterruptedException {
        List<String> keys = new ArrayList<>();
        when(redisson.getLock(anyString())).thenAnswer(inv -> {
            keys.add(inv.getArgument(0));
            return lock;
        });
        when(lock.tryLock(0, -1, TimeUnit.SECONDS)).thenReturn(true);
        when(lock.isHeldByCurrentThread()).thenReturn(true);

        runner.run("a", () -> { });
        runner.run("b", () -> { });

        assertEquals(2, keys.stream().distinct().count(), "different jobs must not share a lock");
    }

    @Test
    public void blankNameIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> runner.run(" ", () -> { }));
        assertThrows(IllegalArgumentException.class, () -> runner.run(null, () -> { }));
    }

    @Test
    public void nullBodyIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> runner.run("job-a", null));
    }

    @Test
    public void jobNamesAreTheDocumentedOnes() {
        // The lock key is the only thing keeping two replicas apart; a rename would silently
        // let two differently-named jobs run concurrently over the same data.
        assertEquals("history-data-clean", HistoryDataCleanJob.JOB_NAME);
        assertEquals("history-data-sync", HistoryDataSyncJob.JOB_NAME);
    }

    @Test
    public void unlockFailureDoesNotEscape() throws InterruptedException {
        when(lock.tryLock(0, -1, TimeUnit.SECONDS)).thenReturn(true);
        when(lock.isHeldByCurrentThread()).thenReturn(true);
        doThrow(new RuntimeException("redis gone")).when(lock).unlock();

        // Must not propagate: the scheduler thread would die.
        assertDoesNotThrow(() -> runner.run("job-a", () -> { }));
    }
}
