package com.ruoyi.system.hotel.util;

import java.nio.charset.StandardCharsets;
import java.security.KeyFactory;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.Signature;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.util.Base64;
import java.util.Map;
import java.util.TreeMap;

/**
 * 支付宝 RSA2 签名/验签（无需引入 SDK）
 */
public class AlipaySignUtils
{
    /** 生成待签名字符串：按 key 升序，排除 sign、sign_type 与空值 */
    public static String buildSignContent(Map<String, String> params)
    {
        TreeMap<String, String> sorted = new TreeMap<>(params);
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, String> entry : sorted.entrySet())
        {
            String key = entry.getKey();
            String value = entry.getValue();
            if ("sign".equals(key) || "sign_type".equals(key) || value == null || value.isEmpty())
            {
                continue;
            }
            if (sb.length() > 0)
            {
                sb.append('&');
            }
            sb.append(key).append('=').append(value);
        }
        return sb.toString();
    }

    public static String sign(Map<String, String> params, String privateKey) throws Exception
    {
        String content = buildSignContent(params);
        byte[] keyBytes = Base64.getDecoder().decode(privateKey.replaceAll("\\s", ""));
        PrivateKey key = KeyFactory.getInstance("RSA").generatePrivate(new PKCS8EncodedKeySpec(keyBytes));
        Signature signature = Signature.getInstance("SHA256withRSA");
        signature.initSign(key);
        signature.update(content.getBytes(StandardCharsets.UTF_8));
        return Base64.getEncoder().encodeToString(signature.sign());
    }

    public static boolean verify(Map<String, String> params, String publicKey)
    {
        try
        {
            String sign = params.get("sign");
            if (sign == null)
            {
                return false;
            }
            String content = buildSignContent(params);
            byte[] keyBytes = Base64.getDecoder().decode(publicKey.replaceAll("\\s", ""));
            PublicKey key = KeyFactory.getInstance("RSA").generatePublic(new X509EncodedKeySpec(keyBytes));
            Signature signature = Signature.getInstance("SHA256withRSA");
            signature.initVerify(key);
            signature.update(content.getBytes(StandardCharsets.UTF_8));
            return signature.verify(Base64.getDecoder().decode(sign));
        }
        catch (Exception e)
        {
            return false;
        }
    }
}
