package com.ruoyi.system.hotel.domain;

import java.math.BigDecimal;
import java.util.Date;

/**
 * 酒店支付流水对象 hotel_payment
 */
public class HotelPayment
{
    private Long paymentId;
    private String payNo;
    private Long orderId;
    private String orderNo;
    private String payType;
    private BigDecimal amount;
    private String status;
    private String tradeNo;
    private Date payTime;
    private String notifyContent;
    private Date createTime;
    private Date updateTime;

    public Long getPaymentId() { return paymentId; }
    public void setPaymentId(Long paymentId) { this.paymentId = paymentId; }
    public String getPayNo() { return payNo; }
    public void setPayNo(String payNo) { this.payNo = payNo; }
    public Long getOrderId() { return orderId; }
    public void setOrderId(Long orderId) { this.orderId = orderId; }
    public String getOrderNo() { return orderNo; }
    public void setOrderNo(String orderNo) { this.orderNo = orderNo; }
    public String getPayType() { return payType; }
    public void setPayType(String payType) { this.payType = payType; }
    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getTradeNo() { return tradeNo; }
    public void setTradeNo(String tradeNo) { this.tradeNo = tradeNo; }
    public Date getPayTime() { return payTime; }
    public void setPayTime(Date payTime) { this.payTime = payTime; }
    public String getNotifyContent() { return notifyContent; }
    public void setNotifyContent(String notifyContent) { this.notifyContent = notifyContent; }
    public Date getCreateTime() { return createTime; }
    public void setCreateTime(Date createTime) { this.createTime = createTime; }
    public Date getUpdateTime() { return updateTime; }
    public void setUpdateTime(Date updateTime) { this.updateTime = updateTime; }
}
