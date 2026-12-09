package com.ruoyi.system.hotel.domain.form;

import java.math.BigDecimal;

/**
 * 入住登记请求
 */
public class CheckinForm
{
    private Long orderId;
    private Long roomId;
    private String realName;
    private String phone;
    private String gender;
    private BigDecimal deposit;
    private String faceVerified;
    private String remark;

    public Long getOrderId() { return orderId; }
    public void setOrderId(Long orderId) { this.orderId = orderId; }
    public Long getRoomId() { return roomId; }
    public void setRoomId(Long roomId) { this.roomId = roomId; }
    public String getRealName() { return realName; }
    public void setRealName(String realName) { this.realName = realName; }
    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }
    public String getGender() { return gender; }
    public void setGender(String gender) { this.gender = gender; }
    public BigDecimal getDeposit() { return deposit; }
    public void setDeposit(BigDecimal deposit) { this.deposit = deposit; }
    public String getFaceVerified() { return faceVerified; }
    public void setFaceVerified(String faceVerified) { this.faceVerified = faceVerified; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
}
