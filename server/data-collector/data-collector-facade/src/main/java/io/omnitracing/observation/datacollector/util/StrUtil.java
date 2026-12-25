package io.omnitracing.observation.datacollector.util;

/**
 * @create 2024/12/25 17:10
 */
public class StrUtil {

    /**
     * 替换字符串部分字符
     *
     * @param str
     * @param startInclude
     * @param endExclude
     * @param replacedChar
     * @return
     */
    public static String replace(CharSequence str, int startInclude, int endExclude, char replacedChar) {
        if (str == null || str.length() == 0) {
            return null == str ? null : str.toString();
        } else {
            String originalStr = str.toString();
            int[] strCodePoints = originalStr.codePoints().toArray();
            int strLength = strCodePoints.length;
            if (startInclude > strLength) {
                return originalStr;
            } else {
                if (endExclude > strLength) {
                    endExclude = strLength;
                }

                if (startInclude > endExclude) {
                    return originalStr;
                } else {
                    StringBuilder stringBuilder = new StringBuilder();

                    for (int i = 0; i < strLength; ++i) {
                        if (i >= startInclude && i < endExclude) {
                            stringBuilder.append(replacedChar);
                        } else {
                            stringBuilder.append(new String(strCodePoints, i, 1));
                        }
                    }

                    return stringBuilder.toString();
                }
            }
        }
    }
}
