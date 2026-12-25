package io.omnitracing.flink.jaeger.trace.processor.utils;

import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

public class ShortHashUtil {

    private static final char[] BASE62 =
            "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz".toCharArray();

    /**
     * SHA-256 -> 128 bit -> Base62
     *
     * 最终长度最多约 22 个字符
     */
    public static String hash(String input) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");

            byte[] hash = digest.digest(
                    input.getBytes(StandardCharsets.UTF_8)
            );

            // 取 SHA-256 前 128 bit
            byte[] first16Bytes = new byte[16];
            System.arraycopy(hash, 0, first16Bytes, 0, 16);

            // 转成正整数
            BigInteger number = new BigInteger(1, first16Bytes);

            // Base62
            return toBase62(number);

        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 not supported", e);
        }
    }

    private static String toBase62(BigInteger number) {
        if (number.equals(BigInteger.ZERO)) {
            return "0";
        }

        StringBuilder result = new StringBuilder();

        BigInteger base = BigInteger.valueOf(62);

        while (number.compareTo(BigInteger.ZERO) > 0) {
            BigInteger[] divideAndRemainder = number.divideAndRemainder(base);

            result.append(BASE62[divideAndRemainder[1].intValue()]);

            number = divideAndRemainder[0];
        }

        return result.reverse().toString();
    }

}