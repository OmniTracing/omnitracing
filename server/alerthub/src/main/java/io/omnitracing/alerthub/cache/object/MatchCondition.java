package io.omnitracing.alerthub.cache.object;

import java.util.Arrays;

public class MatchCondition {

    public static final String IN_OPER = "in";
    public static final String NOTIN_OPER = "notin";

    // IN / NOTIN
    private String oper;
    private String key;
    private String[] vals;

    public MatchCondition() {}

    public MatchCondition(String key, String oper, String[] vals) {
        this.key = key;
        this.oper = oper;
        this.vals = vals;
    }

    public String getOper() {
        return oper;
    }

    public void setOper(String oper) {
        this.oper = oper;
    }

    public String getKey() {
        return key;
    }

    public void setKey(String key) {
        this.key = key;
    }

    public String[] getVals() {
        return vals;
    }

    public void setVals(String[] vals) {
        this.vals = vals;
    }

    @Override
    public String toString() {
        return "MatchCondition{" +
                "oper='" + oper + '\'' +
                ", key='" + key + '\'' +
                ", vals=" + Arrays.toString(vals) +
                '}';
    }
}
