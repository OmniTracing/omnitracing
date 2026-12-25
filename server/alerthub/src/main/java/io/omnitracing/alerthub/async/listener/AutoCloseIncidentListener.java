package io.omnitracing.alerthub.async.listener;

import io.omnitracing.alerthub.cache.CacheManager;
import io.omnitracing.alerthub.cache.object.ActiveIncident;
import io.omnitracing.alerthub.common.constants.AlertDispatcherConstants;
import io.omnitracing.alerthub.common.enums.AuditSourceEnum;
import io.omnitracing.alerthub.exception.BizException;
import io.omnitracing.alerthub.service.IncidentService;
import io.omnitracing.alerthub.util.concurrent.DefaultThreadFactory;
import org.redisson.api.RBlockingQueue;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import static io.omnitracing.alerthub.cache.CacheKey.INCIDENT_AUTO_CLOSE_DELAYED_QUEUE;

@Component
public class AutoCloseIncidentListener {

    private final CacheManager cacheManager;

    private final IncidentService incidentService;

    private final ExecutorService executor =
            Executors.newSingleThreadExecutor(new DefaultThreadFactory("AutoCloseIncidentListener"));

    public AutoCloseIncidentListener(IncidentService incidentService,
                                     CacheManager cacheManager) {
        this.incidentService = incidentService;
        this.cacheManager = cacheManager;
        executor.submit(new AutoCloseListener());
    }

    class AutoCloseListener implements Runnable {

        private final Logger logger = LoggerFactory.getLogger(AutoCloseListener.class);

        @Override
        public void run() {
            RBlockingQueue<String> autoCloseIncObjectQueue =
                    cacheManager.getRBlockingQ(INCIDENT_AUTO_CLOSE_DELAYED_QUEUE.format());
            while (true) {
                try {

                    String incId = autoCloseIncObjectQueue.take();
                    incidentService.close(new String[]{incId}, AlertDispatcherConstants.SYSTEM_CLOSE, AuditSourceEnum.AUTORSLV.getName());

                } catch (InterruptedException ignore) {
                    logger.error(this.getClass().getSimpleName() + " is interrupted");
                    break;
                } catch (BizException e) {
                    throw new RuntimeException(e);
                }
            }
        }
    }


}
