package io.omnitracing.alerthub.handler;

import com.google.common.collect.Sets;

import java.util.*;

public class Test {

    public static void main(String[] args) {
//        //模拟数据
//        Set<String> list1 = new HashSet<>();
//        Set<String> list2 = new HashSet<>();
//        for (int i = 1; i <= 1000000; i++) {
//            list1.add(UUID.randomUUID().toString());
//            list2.add(UUID.randomUUID().toString());
//        }
//        //记录开始时间
//        long startTime = System.currentTimeMillis();
//        //最后结果集
//        Set<String> resultList = new HashSet<>();
//
//        resultList = Sets.intersection(Sets.newHashSet(list1), Sets.newHashSet(list2)).immutableCopy();
//
//        System.out.println("耗时：" + (System.currentTimeMillis() - startTime) + "ms");
//        System.out.println(resultList.size());
//

//        String webhook = "https://example.com/webhook/send?key=REPLACE_ME";
        String webhook = "http://in.example.com/webhook/send?key=REPLACE_ME";
        webhook = webhook.replaceFirst("https", "http");
        webhook = webhook.replaceFirst("http://example.com", "http://internal.example.com");
        System.out.printf(webhook);
    }

}
