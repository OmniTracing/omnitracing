package io.omnitracing.alerthub.exception;

import java.util.HashMap;
import java.util.Map;

public enum ErrorCode {

    OK("_200K", "OK"),

    INVALID_USER("I403OU", "Invalid User"),

    INVALID_API_PATH("I400PH", "Invalid Api Path"),

    INVALID_API_PARAMETER("I400AP", "Invalid Api Parameter: {}"),

    SECURITY_UNSAFE_CONNECTION("X400UC", "Unsafe connection, url - {}"),

    SERVER_INTERNAL_ERROR("X500ER",  "Internal Server Error, {}"),

    BIZ_ERROR("X500BIZ", "Business Error: {}"),

    UNKNOWN_ERROR("X500UN", "Unknown Error: {}"),

    CLIENT_ERROR("X502ER",  "Client Error: {}"),

    CLIENT_TIMEOUT("X504TO", "Client Timeout"),

    ;

    private final int statusCode;
    private final ErrorType errorType;
    private final String code;
    private final String format;

    ErrorCode(String code, String format) {
        this.statusCode = Integer.parseInt(code.substring(1, 4));
        this.format = format;
        this.errorType = ErrorType.fromCharacter(code.charAt(0));
        this.code = statusCode == 200 ? "0" : code;
    }

    public int getStatusCode() {
        return statusCode;
    }

    public String getCode() {
        return code;
    }

    public String getFormat() {
        return format;
    }

    public String formatMessage(Object... args) {
        if (args == null || args.length == 0) {
            return format;
        }
        String s = format;
        for (Object a: args) {
            try {
                s = s.replaceFirst("\\{}", a != null ? a.toString() : "");
            } catch (Exception ex) {
                s = s + (a != null ? a.toString() : "");
            }
        }
        return s;
    }

    private static Map<String, ErrorCode> codes;

    private static void add(ErrorCode e) {
        if (codes == null) {
            codes = new HashMap<>();
        }
        if (codes.containsKey(e.code)) {
            throw new RuntimeException("Duplicate code: " + e.code);
        }
        codes.put(e.code, e);
    }

    public static ErrorCode ofCode(String s) {
        return codes.get(s);
    }
}
