package io.omnitracing.observation.core.storage.log.model;

import lombok.Data;

import java.util.List;

/**
 * {
 *   "status": "success",
 *   "data": {
 *     "resultType": "vector",
 *     "result": [
 *       {
 *         "metric": {
 *           "__name__": "count(*)",
 *           "level": "info"
 *         },
 *         "value": [
 *           1704153600,
 *           "20395342"
 *         ]
 *       },
 *       {
 *         "metric": {
 *           "__name__": "count(*)",
 *           "level": "warn"
 *         },
 *         "value": [
 *           1704153600,
 *           "1239222"
 *         ]
 *       },
 *       {
 *         "metric": {
 *           "__name__": "count(*)",
 *           "level": "error"
 *         },
 *         "value": [
 *           1704153600,
 *           "832"
 *         ]
 *       },
 *     ]
 *   }
 * }
 *
 * {
 *     "status": "success",
 *     "data": {
 *         "resultType": "vector",
 *         "result": [
 *             {
 *                 "metric": {
 *                     "__name__": "hitlogs",
 *                     "service.name": "order-service",
 *                     "service.instance.id": "192.0.2.10"
 *                 },
 *                 "value": [
 *                     1766408995.1943798,
 *                     "12"
 *                 ]
 *             }
 *         ]
 *     }
 * }
 */
@Data
public class LogStats {

    private String status;

    private SeriesData data;

    @Data
    private static class SeriesData {

        private String resultType;

        private List<Series> result;

    }

}
