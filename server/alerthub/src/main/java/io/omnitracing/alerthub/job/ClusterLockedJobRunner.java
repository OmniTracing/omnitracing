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
package io.omnitracing.alerthub.job;

import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * Runs a scheduled job body on at most one node per firing.
 *
 * <p>Why this exists: these jobs were previously triggered by an external xxl-job admin,
 * which dispatched a single trigger to one executor. Spring's in-process {@code @Scheduled}
 * has no such notion — on a multi-replica deployment every pod fires at the same wall-clock
 * instant, so a delete/sync job would run concurrently against the same rows.
 *
 * <p>Mechanism: a Redis lock via Redisson (already a dependency for other coordination).
 * Every node wakes up on schedule, attempts a non-blocking acquire, and only the winner runs
 * the body. Losers skip that firing rather than waiting, because a firing that queues behind
 * another node's run is not useful work.
 *
 * <p>Guarantee is mutual exclusion, not exactly-once:
 * <ul>
 *   <li>The lock is acquired without a lease time, so Redisson's watchdog renews it for as
 *       long as the body runs. A job that legitimately takes hours will not lose the lock
 *       mid-flight (a fixed lease would be a silent double-run bug waiting for a slow day).</li>
 *   <li>If the holder crashes, the watchdog stops renewing and the lock expires; the next
 *       scheduled firing on another node proceeds. The interrupted run is not resumed.</li>
 * </ul>
 *
 * <p>Requires Redis to be reachable: if {@code tryLock} throws, the job does <em>not</em> run.
 * That direction is deliberate — for these jobs a skipped run is recoverable on the next
 * schedule, whereas a duplicate concurrent run is not.
 */
@Component
@Slf4j
public class ClusterLockedJobRunner {

    /** Prefix keeps these locks identifiable in Redis next to the business keys. */
    static final String LOCK_PREFIX = "alerthub:job:lock:";

    @Autowired
    private RedissonClient redisson;

    /**
     * Acquires the cluster lock for {@code jobName} and runs {@code body} if this node won.
     *
     * @param jobName stable logical job name, used as the lock key
     * @param body    the job body; exceptions are caught and logged so a failing run does not
     *                propagate into the scheduler thread
     * @return true if this node ran the body, false if another node held the lock or the
     *         acquire failed
     */
    public boolean run(String jobName, Runnable body) {
        if (jobName == null || jobName.trim().isEmpty()) {
            throw new IllegalArgumentException("jobName must not be blank");
        }
        if (body == null) {
            throw new IllegalArgumentException("body must not be null");
        }
        String key = LOCK_PREFIX + jobName;

        RLock lock;
        try {
            lock = redisson.getLock(key);
        } catch (RuntimeException e) {
            log.error("[cluster-job] cannot obtain lock object for {}; skipping this firing", jobName, e);
            return false;
        }

        boolean acquired;
        try {
            // waitTime=0: never queue behind another node's run.
            // leaseTime=-1: enable the watchdog so the lock is renewed while the body runs.
            acquired = lock.tryLock(0, -1, java.util.concurrent.TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            log.warn("[cluster-job] interrupted while acquiring lock for {}; skipping", jobName);
            return false;
        } catch (RuntimeException e) {
            log.error("[cluster-job] failed to acquire lock for {}; skipping this firing", jobName, e);
            return false;
        }

        if (!acquired) {
            log.info("[cluster-job] {} is already running on another node; skipping", jobName);
            return false;
        }

        try {
            log.info("[cluster-job] {} acquired lock on this node, starting", jobName);
            body.run();
            log.info("[cluster-job] {} finished", jobName);
            return true;
        } catch (Exception e) {
            // Never rethrow: the body failure must not kill the scheduler thread, and the
            // lock must still be released by finally.
            log.error("[cluster-job] {} failed", jobName, e);
            return false;
        } finally {
            releaseQuietly(lock, key);
        }
    }

    private void releaseQuietly(RLock lock, String key) {
        try {
            // The watchdog may have already released it if the JVM paused long enough for the
            // lease to lapse; forceUnlock on a lock we do not hold would release someone
            // else's, so check ownership first.
            if (lock.isHeldByCurrentThread()) {
                lock.unlock();
            } else {
                log.warn("[cluster-job] lock {} no longer held by this thread at release time", key);
            }
        } catch (Exception e) {
            log.error("[cluster-job] failed to release lock {}", key, e);
        }
    }
}
