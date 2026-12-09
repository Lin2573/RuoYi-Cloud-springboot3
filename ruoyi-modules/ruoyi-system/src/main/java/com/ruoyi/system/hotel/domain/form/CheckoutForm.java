package com.ruoyi.system.hotel.domain.form;

import java.math.BigDecimal;

/**
 * 退房结账请求
 */
public class CheckoutForm
{
    private Long checkinId;
    private BigDecimal otherAmount;
    private String remark;

    public Long getCheckinId() { return checkinId; }
    public void setCheckinId(Long checkinId) { this.checkinId = checkinId; }
    public BigDecimal getOtherAmount() { return otherAmount; }
    public void setOtherAmount(BigDecimal otherAmount) { this.otherAmount = otherAmount; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
}
