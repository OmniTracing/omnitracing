import java.util.concurrent.TimeUnit;

/**
 * @date 2025/5/7
 * @description 测试guava的cache
 */
public class TestCache {

    public static void main(String[] args) throws InterruptedException {
        for (int i = 0; i < 200; i++) {
            CacheUtil.putToCache(String.valueOf(i), "value-" + i);
        }
        for (int i = 0; i < 200; i++) {
            String cacheVal = CacheUtil.getFromCache(String.valueOf(i));
            System.out.println("key:" + i + ",value:" + cacheVal);
        }
        System.out.println(CacheUtil.getCacheSize());
        System.out.println(CacheUtil.getCacheStats());

        TimeUnit.SECONDS.sleep(3);
        for (int i = 0; i < 200; i++) {
            CacheUtil.putToCache(String.valueOf(i), "value-" + i);
        }
        TimeUnit.SECONDS.sleep(3);
        System.out.println("再次访问缓存");
        System.out.println(CacheUtil.getCacheStats());
        for (int i = 0; i < 200; i++) {
            String cacheVal = CacheUtil.getFromCache(String.valueOf(i));
            System.out.println("key:" + i + ",value:" + cacheVal);
        }
    }
}
