package io.omnitracing.alerthub.handler;

import io.omnitracing.alerthub.Bootstrap;
import io.omnitracing.alerthub.cache.CacheManager;
import io.omnitracing.alerthub.cache.object.ActiveIncident;
import io.omnitracing.alerthub.cache.object.PeriodWindow;
import io.omnitracing.alerthub.common.enums.AlertUpgradeTypeEnum;
import io.omnitracing.alerthub.service.impl.AlertService;
import org.apache.commons.lang3.time.DateFormatUtils;
import org.junit.After;
import org.junit.Before;
import org.junit.FixMethodOrder;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.junit4.SpringJUnit4ClassRunner;

import java.security.MessageDigest;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

@FixMethodOrder
@RunWith(SpringJUnit4ClassRunner.class)
@SpringBootTest(classes = Bootstrap.class, webEnvironment = SpringBootTest.WebEnvironment.DEFINED_PORT)
public class CurdTestSuite {

    private final List<ActiveIncident> incidents = new ArrayList<>();

//    @Autowired
//    private CacheManager cacheManager;
//
//    @Autowired
//    private AlertService alertService;


    @Before
    public void init() {

    }

    @After
    public void clear() {
    }

    @Test
    public void testA() throws Exception {
//        boolean relationExists = alertService.existsIncidentRef(1, "abc", "bcd");
//        System.out.println(relationExists);

    }

    public static void main(String[] args) {
        String key = "labels.assert_rule";
        if (key.startsWith("labels.") && key.length() > 7) {
            key = key.substring(7).trim();
        }
        System.out.println(key);


        Map<String, Object> a = new HashMap<>();
        a.put("a", "123");
        a.put("b", "Li博宇");
        a.put("c", 999);
        a.put("d", 999);

        Map<String, Object> b = new HashMap<>();
        b.put("a", "123");
        b.put("b", "Li博宇");
        b.put("c", 999);

        System.out.println(a.equals(b));

//        System.out.println(decodeAndHash("sIwt0QIdS5fAgcPYriW4mg=="));
        System.out.println(decodeAndHash("b08c2dd1021d4b97c081c3d8ae25b89a"));

//        System.out.println(DateFormatUtils.format(new Date(TimeUnit.SECONDS.toMillis(1707306918)), "yyyy-MM-dd HH:mm:ss"));
//
        // .*this channel [id: .*
        System.out.println("abcdecfthis channel [id:\\ .+jsjsajda".matches(".*" + Pattern.quote("this channel [id:\\ .+")+".*"));

        System.out.println(processAndEscape("*this chan*nel [id: *"));
        System.out.println("abcdecfthis chan jjjj nel [id: \\ .+jsjsajda".matches(processAndEscape("*this chan*nel [id: *")));

//        System.out.println(CurdTestSuite.doMatch("api-server-182-ssasa", new String[]{"/api-server-\\d+-.*/"}));
//        System.out.println(CurdTestSuite.doMatch("aaa sadwqdqwd bbb", new String[]{"aaa * bbb"}));
//        System.out.println(CurdTestSuite.doMatch("aaa sadwqdqwd bbb", new String[]{"aaa sadwqdqwd bbb"}));
//        System.out.println(CurdTestSuite.doMatch("aaa sadwqdqwd bbb", new String[]{"aaa sadwqdqwd bbbc"}));
//
//
//
//        PeriodWindow pw = new PeriodWindow(new int[]{3, 4}, "15:04", "15:05");
//        System.out.println(pw.isEffective(1711004580L));
//
//        String daysStr = String.join(",", Arrays.stream(new int[]{1,2,3,4,5,6,7}).boxed().map(String::valueOf).toArray(String[]::new));
//        System.out.println(daysStr);
//
//
//        System.out.println("this channel [id: 0x4b53e229, /127.0.0.1:27044 :> /10.0.0.10:46801] has er".matches(".*"));
//
//        Integer a = 2;
//        System.out.println(AlertUpgradeTypeEnum.NOT_CLOSE_AND_NOT_HANDLING.getCode().equals(a));

    }

        public static String decodeAndHash(String base64Str) {
            try {
                // Decode the Base64 string
                byte[] decodedBytes = Base64.getDecoder().decode(base64Str);

                // Create a MessageDigest instance for MD5
                MessageDigest md = MessageDigest.getInstance("MD5");

                // Hash the decoded bytes
                byte[] hashedBytes = md.digest(decodedBytes);

                // Convert the hashed bytes to a hexadecimal string
                StringBuilder sb = new StringBuilder();
                for (byte b : hashedBytes) {
                    sb.append(String.format("%02x", b));
                }

                return sb.toString();
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
        }

    public static String processAndEscape(String str) {
        StringBuilder sb = new StringBuilder();
        String[] parts = str.split("\\*", -1);
        for (int i = 0; i < parts.length; i++) {
            if (!parts[i].isEmpty()) {
                sb.append(Pattern.quote(parts[i]));
            }
            if (i < parts.length - 1) {
                sb.append(".*");
            }
        }
        return sb.toString();
    }


    public static boolean doMatch(String sampleVal, String[] cvs) {
        for (String cv : cvs) {
            if (cv.startsWith("/") && cv.endsWith("/")) {
                String regex = cv.substring(1, cv.length() - 1);
                if (sampleVal.matches(regex)) {
                    return true;
                }
            }
            else if (cv.contains("*")) {
                String regex = cv.replace("*", ".*");
                if (sampleVal.matches(regex)) {
                    return true;
                }
            } else {
                // 精确匹配
                if (sampleVal.equals(cv)) {
                    return true;
                }
            }
        }
        return false;
    }

}
