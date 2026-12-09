package com.ruoyi.system.hotel.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 酒店支付配置（Nacos 中 hotel.pay.* 可覆盖）
 */
@Component
@ConfigurationProperties(prefix = "hotel.pay")
public class HotelPayProperties
{
    /** 支付模式：mock（本地模拟，默认）/ alipay（支付宝沙箱） */
    private String mode = "mock";

    /** 支付宝应用ID（沙箱） */
    private String appId = "";

    /** 应用私钥（PKCS8，Base64，单行） */
    private String privateKey = "";

    /** 支付宝公钥（Base64，单行） */
    private String publicKey = "";

    /** 支付宝网关地址 */
    private String gateway = "https://openapi-sandbox.dl.alipaydev.com/gateway.do";

    /** 异步通知地址（建议直连 system 服务：http://127.0.0.1:9201/hotel/pay/notify） */
    private String notifyUrl = "";

    /** 同步跳转地址 */
    private String returnUrl = "";

    public String getMode() { return mode; }
    public void setMode(String mode) { this.mode = mode; }
    public String getAppId() { return appId; }
    public void setAppId(String appId) { this.appId = appId; }
    public String getPrivateKey() { return privateKey; }
    public void setPrivateKey(String privateKey) { this.privateKey = privateKey; }
    public String getPublicKey() { return publicKey; }
    public void setPublicKey(String publicKey) { this.publicKey = publicKey; }
    public String getGateway() { return gateway; }
    public void setGateway(String gateway) { this.gateway = gateway; }
    public String getNotifyUrl() { return notifyUrl; }
    public void setNotifyUrl(String notifyUrl) { this.notifyUrl = notifyUrl; }
    public String getReturnUrl() { return returnUrl; }
    public void setReturnUrl(String returnUrl) { this.returnUrl = returnUrl; }
}
