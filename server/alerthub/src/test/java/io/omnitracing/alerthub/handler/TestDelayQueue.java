package io.omnitracing.alerthub.handler;

import org.elasticsearch.action.search.SearchTask;
import org.redisson.Redisson;
import org.redisson.api.RBlockingQueue;
import org.redisson.api.RDelayedQueue;
import org.redisson.api.RedissonClient;
import org.redisson.config.Config;

import java.util.concurrent.CopyOnWriteArraySet;
import java.util.concurrent.TimeUnit;

/**
 * @create 2024/3/11 19:58
 * @description
 */
public class TestDelayQueue {

    public static void main(String[] args) {
        Config config = new Config();
        config.useSingleServer().setAddress("redis://127.0.0.1:6379");
        RedissonClient redisson = Redisson.create(config);
        RBlockingQueue<String> blockingQueue = redisson.getBlockingQueue("dest_queue1");
        RDelayedQueue<String> delayedQueue = redisson.getDelayedQueue(blockingQueue);
        CopyOnWriteArraySet<String> idSet = new CopyOnWriteArraySet();
        for (int i = 0; i < 10; i++) {
            Thread thread = new Thread() {
                public void run() {
                    System.out.println(Thread.currentThread().getName() + "：线程启动！");
                    while (true) {
                        try {
                            String item = blockingQueue.take();
                            if (idSet.contains(item)) {
                                System.out.println("已经消费过数据了：" + item);
                            }
                            //阻塞队列有数据就返回，否则wait
                            System.err.println(Thread.currentThread().getName() + ":" + item);
                        } catch (InterruptedException e) {
                            e.printStackTrace();
                        }
                    }
                }
            };
            thread.start();
        }

        for (int i = 1; i <= 10000; i++) {
            // 向阻塞队列放入数据
            delayedQueue.offer(i + "", 5, TimeUnit.SECONDS);
        }
    }
}
