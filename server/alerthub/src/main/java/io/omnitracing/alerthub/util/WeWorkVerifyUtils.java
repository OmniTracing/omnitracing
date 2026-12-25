package io.omnitracing.alerthub.util;

import lombok.extern.slf4j.Slf4j;
import org.apache.commons.codec.binary.Base64;
import org.springframework.util.StringUtils;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;
import org.xml.sax.InputSource;

import javax.crypto.Cipher;
import javax.crypto.spec.IvParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import java.io.StringReader;
import java.nio.charset.Charset;
import java.security.MessageDigest;
import java.util.Arrays;

/**
 * @create 2024/1/24 16:09
 * @description 企业微信回调后的校验工具
 */
public class WeWorkVerifyUtils {

    public static final int MAX_MESSAGE_LENGTH = 1024 * 1024;
    public static Charset CHARSET = Charset.forName("utf-8");
    public static int BLOCK_SIZE = 32;

    /**
     * 计算签名
     * <p>
     * dev_msg_signature=sha1(sort(token、timestamp、nonce、msg_encrypt))。
     * <p>
     * sort的含义是将参数值按照字母字典排序，然后从小到大拼接成一个字符串
     * sha1处理结果要编码为可见字符，编码的方式是把每字节散列值打印为%02x（即16进制，C printf语法）格式，全部小写
     * <p>
     * 比较dev_msg_signature和msg_signature是否相等，相等则表示验证通过
     * 在被动响应消息时，企业同样需要用如上方法生成签名并传给企业微信
     *
     * @param token
     * @param msgSignature
     * @param timestamp
     * @param nonce
     * @param msgEncrypt
     * @return
     */
    public static boolean verifyCallbackSignature(String token, String msgSignature, String timestamp, String nonce,
                                                  String msgEncrypt) {
        String[] forSort = new String[]{token, timestamp, nonce, msgEncrypt};
        // 按字典表排序
        Arrays.sort(forSort);
        StringBuilder sb = new StringBuilder();
        for (String o : forSort) {
            sb.append(o);
        }
        // 待验证字符串
        String forVerify = sb.toString();
        String mySignature = getSHA1(forVerify);
        return msgSignature.equals(mySignature);
    }

    /**
     * 解密
     */
    public static String decrypt(String msgEncrypt, String encodingAesKey, String receiveId) {
        byte[] aesKey = Base64.decodeBase64(String.format("%s=", encodingAesKey));
        return decrypt(msgEncrypt, aesKey, receiveId);
    }

    /**
     * 解析加密报文
     *
     * @param msgEncrypt
     * @return
     */
    public static String getMsgEncrypt(String msgEncrypt) {
        return extractMsgEncryptFromXML(msgEncrypt);
    }

    /**
     * 抽取节点
     *
     * @param xmlText
     * @return
     */
    public static Element extractRoot(String xmlText) {
        try {
            DocumentBuilderFactory dbf = DocumentBuilderFactory.newInstance();

            String feature = null;
            // This is the PRIMARY defense. If DTDs (doctypes) are disallowed, almost all XML entity attacks are
            // prevented
            // Xerces 2 only - http://xerces.apache.org/xerces2-j/features.html#disallow-doctype-decl
            feature = "http://apache.org/xml/features/disallow-doctype-decl";
            dbf.setFeature(feature, true);

            // If you can't completely disable DTDs, then at least do the following:
            // Xerces 1 - http://xerces.apache.org/xerces-j/features.html#external-general-entities
            // Xerces 2 - http://xerces.apache.org/xerces2-j/features.html#external-general-entities
            // JDK7+ - http://xml.org/sax/features/external-general-entities
            feature = "http://xml.org/sax/features/external-general-entities";
            dbf.setFeature(feature, false);

            // Xerces 1 - http://xerces.apache.org/xerces-j/features.html#external-parameter-entities
            // Xerces 2 - http://xerces.apache.org/xerces2-j/features.html#external-parameter-entities
            // JDK7+ - http://xml.org/sax/features/external-parameter-entities
            feature = "http://xml.org/sax/features/external-parameter-entities";
            dbf.setFeature(feature, false);

            // Disable external DTDs as well
            feature = "http://apache.org/xml/features/nonvalidating/load-external-dtd";
            dbf.setFeature(feature, false);

            // and these as well, per Timothy Morgan's 2014 paper: "XML Schema, DTD, and Entity Attacks"
            dbf.setXIncludeAware(false);
            dbf.setExpandEntityReferences(false);

            // And, per Timothy Morgan: "If for some reason support for inline DOCTYPEs are a requirement, then
            // ensure the entity settings are disabled (as shown above) and beware that SSRF attacks
            // (http://cwe.mitre.org/data/definitions/918.html) and denial
            // of service attacks (such as billion laughs or decompression bombs via "jar:") are a risk."

            // remaining parser logic
            DocumentBuilder db = dbf.newDocumentBuilder();
            StringReader sr = new StringReader(xmlText);
            InputSource is = new InputSource(sr);
            Document document = db.parse(is);

            Element root = document.getDocumentElement();
            return root;
        } catch (Exception e) {
            throw new RuntimeException("解析XML失败", e);
        }

    }

    /**
     * 提取出回调的xml数据包中的加密消息
     *
     * @param xmlText 待提取的xml字符串
     * @return 提取出的加密消息字符串
     */
    public static String extractMsgEncryptFromXML(String xmlText) {
        try {
            DocumentBuilderFactory dbf = DocumentBuilderFactory.newInstance();

            String feature = null;
            // This is the PRIMARY defense. If DTDs (doctypes) are disallowed,
            // almost all XML entity attacks are prevented
            // Xerces 2 only - http://xerces.apache.org/xerces2-j/features.html#disallow-doctype-decl
            feature = "http://apache.org/xml/features/disallow-doctype-decl";
            dbf.setFeature(feature, true);

            // If you can't completely disable DTDs, then at least do the following:
            // Xerces 1 - http://xerces.apache.org/xerces-j/features.html#external-general-entities
            // Xerces 2 - http://xerces.apache.org/xerces2-j/features.html#external-general-entities
            // JDK7+ - http://xml.org/sax/features/external-general-entities
            feature = "http://xml.org/sax/features/external-general-entities";
            dbf.setFeature(feature, false);

            // Xerces 1 - http://xerces.apache.org/xerces-j/features.html#external-parameter-entities
            // Xerces 2 - http://xerces.apache.org/xerces2-j/features.html#external-parameter-entities
            // JDK7+ - http://xml.org/sax/features/external-parameter-entities
            feature = "http://xml.org/sax/features/external-parameter-entities";
            dbf.setFeature(feature, false);

            // Disable external DTDs as well
            feature = "http://apache.org/xml/features/nonvalidating/load-external-dtd";
            dbf.setFeature(feature, false);

            // and these as well, per Timothy Morgan's 2014 paper: "XML Schema, DTD, and Entity Attacks"
            dbf.setXIncludeAware(false);
            dbf.setExpandEntityReferences(false);

            // And, per Timothy Morgan: "If for some reason support for inline DOCTYPEs are a requirement, then
            // ensure the entity settings are disabled (as shown above) and beware that SSRF attacks
            // (http://cwe.mitre.org/data/definitions/918.html) and denial
            // of service attacks (such as billion laughs or decompression bombs via "jar:") are a risk."

            // remaining parser logic
            DocumentBuilder db = dbf.newDocumentBuilder();
            StringReader sr = new StringReader(xmlText);
            InputSource is = new InputSource(sr);
            Document document = db.parse(is);

            Element root = document.getDocumentElement();
            NodeList nodeList1 = root.getElementsByTagName("Encrypt");
            return nodeList1.item(0).getTextContent();
        } catch (Exception e) {
            throw new RuntimeException("解析XML失败");
        }
    }


    /**
     * 对密文进行解密
     * 1、对密文base64解码
     * 2、使用AESKey做AES解密（注意，不是EncodingAESKey）
     * 3、去掉rand_msg头部的16个随机字节和4个字节的msg_len，截取msg_len长度的部分即为msg，剩下的为尾部的receiveid，如果为空无需校验
     *
     * @param text      需要解密的密文
     * @param aesKey    秘钥
     * @param receiveId 加解密库里，ReceiveId 在各个场景的含义不同：企业应用的回调，表示corpid 第三方事件的回调，表示suiteid
     * @return 解密得到的明文
     */
    public static String decrypt(String text, byte[] aesKey, String receiveId) {
        byte[] original;
        Charset charSet = Charset.forName("UTF-8");
        try {
            // 设置解密模式为AES的CBC模式
            Cipher cipher = Cipher.getInstance("AES/CBC/NoPadding");
            SecretKeySpec keySpec = new SecretKeySpec(aesKey, "AES");
            IvParameterSpec iv = new IvParameterSpec(Arrays.copyOfRange(aesKey, 0, 16));
            cipher.init(Cipher.DECRYPT_MODE, keySpec, iv);

            // 使用BASE64对密文进行解码
            byte[] encrypted = Base64.decodeBase64(text);

            // 解密
            original = cipher.doFinal(encrypted);
        } catch (Exception e) {
            throw new RuntimeException("aes解密失败,error is :" + e.getMessage());
        }

        String content = null;
        String fromReceived = null;
        try {
            // 前16位随机补位字符
            byte[] bytes = decode(original);

            // 4位网络字节序（即有效报文长度）
            byte[] networkOrder = Arrays.copyOfRange(bytes, 16, 20);
            // 还原为int类型
            int msgLength = ((networkOrder[0] & 0xFF) << 24)
                    | ((networkOrder[1] & 0xFF) << 16)
                    | ((networkOrder[2] & 0xFF) << 8)
                    | (networkOrder[3] & 0xFF);
            // 在解密失败时，bytesToInt方法结果可能超大，比如达到2G, 下面 Arrays.copyOfRange会导致OutOfMemory进而进程被kill
            // 大于1MB时认为解密失败
            if (msgLength > MAX_MESSAGE_LENGTH) {
                throw new RuntimeException("企业微信消息解密异常");
            }
            // 获取实际内容
            content = new String(Arrays.copyOfRange(bytes, 20, 20 + msgLength), charSet);

            // 校验id
            fromReceived = new String(Arrays.copyOfRange(bytes, 20 + msgLength, bytes.length),
                    charSet);
        } catch (Throwable e) {
            throw new RuntimeException("解密后得到的buffer非法:" + e.getMessage());
        }
        if (!StringUtils.isEmpty(fromReceived) && !fromReceived.equals(receiveId)) {
            throw new RuntimeException("receiveId校验失败");
        }
        return content;

    }


    /**
     * 用SHA1算法生成安全签名
     *
     * @param str 待验证字符串
     * @return 安全签名
     */
    private static String getSHA1(String str) {
        try {
            // SHA1签名生成
            MessageDigest md = MessageDigest.getInstance("SHA-1");
            md.update(str.getBytes());
            byte[] digest = md.digest();

            StringBuffer hexstr = new StringBuffer();
            String shaHex = "";
            for (int i = 0; i < digest.length; i++) {
                shaHex = Integer.toHexString(digest[i] & 0xFF);
                if (shaHex.length() < 2) {
                    hexstr.append(0);
                }
                hexstr.append(shaHex);
            }
            return hexstr.toString();
        } catch (Exception e) {
            throw new RuntimeException("sha加密生成签名失败");
        }
    }

    /**
     * 获得对明文进行补位填充的字节.
     *
     * @param count 需要进行填充补位操作的明文字节个数
     * @return 补齐用的字节数组
     */
    private static byte[] encode(int count) {
        // 计算需要填充的位数
        int amountToPad = BLOCK_SIZE - (count % BLOCK_SIZE);
        if (amountToPad == 0) {
            amountToPad = BLOCK_SIZE;
        }
        // 获得补位所用的字符
        char padChr = chr(amountToPad);
        String tmp = new String();
        for (int index = 0; index < amountToPad; index++) {
            tmp += padChr;
        }
        return tmp.getBytes(CHARSET);
    }

    /**
     * 删除解密后明文的补位字符
     *
     * @param decrypted 解密后的明文
     * @return 删除补位字符后的明文
     */
    private static byte[] decode(byte[] decrypted) {
        int pad = (int) decrypted[decrypted.length - 1];
        if (pad < 1 || pad > 32) {
            pad = 0;
        }
        return Arrays.copyOfRange(decrypted, 0, decrypted.length - pad);
    }

    /**
     * 将数字转化成ASCII码对应的字符，用于对明文进行补码
     *
     * @param a 需要转化的数字
     * @return 转化得到的字符
     */
    private static char chr(int a) {
        byte target = (byte) (a & 0xFF);
        return (char) target;
    }

}
