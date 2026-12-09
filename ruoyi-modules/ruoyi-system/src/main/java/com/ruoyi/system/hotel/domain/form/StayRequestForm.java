package com.ruoyi.system.hotel.domain.form;

import java.util.Date;
import com.fasterxml.jackson.annotation.JsonFormat;

/**
 * 住客续住/退房申请请求
 */
public class StayRequestForm
{
    private Long checkinId;

    @JsonFormat(pattern = "yyyy-MM-dd")
    private Date newCheckOutDate;

    private String reason;

    public Long getCheckinId() { return checkinId; }
    public void setCheckinId(Long checkinId) { this.checkinId = checkinId; }
    public Date getNewCheckOutDate() { return newCheckOutDate; }
    public void setNewCheckOutDate(Date newCheckOutDate) { this.newCheckOutDate = newCheckOutDate; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
