package com.ruoyi.system.hotel.domain;

import java.math.BigDecimal;
import java.util.Date;
import com.fasterxml.jackson.annotation.JsonFormat;

/**
 * 酒店换房/续住记录对象 hotel_stay_change
 */
public class HotelStayChange
{
    private Long changeId;
    private Long checkinId;
    private String changeType;
    private Long oldRoomId;
    private Long newRoomId;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date oldCheckOut;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date newCheckOut;

    private BigDecimal amount;
    private String reason;
    private String operator;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date createTime;

    /** 非表字段 */
    private String oldRoomNo;
    private String newRoomNo;

    public Long getChangeId() { return changeId; }
    public void setChangeId(Long changeId) { this.changeId = changeId; }
    public Long getCheckinId() { return checkinId; }
    public void setCheckinId(Long checkinId) { this.checkinId = checkinId; }
    public String getChangeType() { return changeType; }
    public void setChangeType(String changeType) { this.changeType = changeType; }
    public Long getOldRoomId() { return oldRoomId; }
    public void setOldRoomId(Long oldRoomId) { this.oldRoomId = oldRoomId; }
    public Long getNewRoomId() { return newRoomId; }
    public void setNewRoomId(Long newRoomId) { this.newRoomId = newRoomId; }
    public Date getOldCheckOut() { return oldCheckOut; }
    public void setOldCheckOut(Date oldCheckOut) { this.oldCheckOut = oldCheckOut; }
    public Date getNewCheckOut() { return newCheckOut; }
    public void setNewCheckOut(Date newCheckOut) { this.newCheckOut = newCheckOut; }
    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
    public String getOperator() { return operator; }
    public void setOperator(String operator) { this.operator = operator; }
    public Date getCreateTime() { return createTime; }
    public void setCreateTime(Date createTime) { this.createTime = createTime; }
    public String getOldRoomNo() { return oldRoomNo; }
    public void setOldRoomNo(String oldRoomNo) { this.oldRoomNo = oldRoomNo; }
    public String getNewRoomNo() { return newRoomNo; }
    public void setNewRoomNo(String newRoomNo) { this.newRoomNo = newRoomNo; }
}
