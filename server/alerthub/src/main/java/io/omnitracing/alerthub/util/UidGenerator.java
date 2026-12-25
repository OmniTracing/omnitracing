package io.omnitracing.alerthub.util;

import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

public class UidGenerator {

    // TODO snowflake
    public static String genUUID() {
        return UUID.randomUUID().toString().replace("-", "");
    }

    public static Long genRandomID() {
        return ThreadLocalRandom.current().nextLong(1000000000);
    }

}
