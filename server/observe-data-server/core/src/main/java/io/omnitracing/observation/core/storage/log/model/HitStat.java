package io.omnitracing.observation.core.storage.log.model;

import lombok.Getter;
import lombok.Setter;

import java.util.List;
import java.util.Map;

/**
 * {
 *     "hits": [
 *         {
 *             "fields": {
 *                 "_stream": "{agent.version=\"1.0.0\",service.instance.id=\"10.0.0.10\",service.name=\"order-service\",service.namespace=\"prod\"}"
 *             },
 *             "timestamps": [
 *                 "2025-12-03T06:13:24Z",
 *                 "2025-12-03T06:13:27Z",
 *                 "2025-12-03T06:13:30Z"
 *             ],
 *             "values": [
 *                 59,
 *                 233,
 *                 162
 *             ],
 *             "total": 19536
 *         }
 *     ]
 * }
 */
@Getter
@Setter
public class HitStat {

    private List<Entry> hits;

    @Getter
    @Setter
    public static final class Entry {

        private Map<String, Object> fields;

        private String[] timestamps = new String[0];

        private long[] values = new long[0];

        private long total = 0;

    }

}
