package io.omnitracing.alerthub.exception;

import java.util.HashMap;
import java.util.Map;

public enum ErrorType {
    OK('_'),

    API('I'),

    INTERNAL('X'),
    ;
    private char prefix;
    ErrorType(char prefix) {
        this.prefix = prefix;
        add(prefix, this);
    }

    public char getPrefix() {
        return prefix;
    }

    private static Map<Character, ErrorType> types;

    private static void add(Character c, ErrorType type) {
        if (types == null) {
            types = new HashMap<Character, ErrorType>();
        }
        if (types.containsKey(c)) {
            throw new IllegalArgumentException("duplicated prefix" + c);
        }
        types.put(c, type);
    }

    public static ErrorType fromCharacter(char c) {
        ErrorType t = types.get(c);
        if (t == null) {
            throw new IllegalArgumentException("unknown prefix:" + c);
        }
        return t;
    }
}
