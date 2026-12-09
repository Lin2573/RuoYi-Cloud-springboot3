package com.ruoyi.system.hotel.domain.form;

/**
 * 换房请求
 */
public class RoomChangeForm
{
    private Long checkinId;
    private Long newRoomId;
    private String reason;

    public Long getCheckinId() { return checkinId; }
    public void setCheckinId(Long checkinId) { this.checkinId = checkinId; }
    public Long getNewRoomId() { return newRoomId; }
    public void setNewRoomId(Long newRoomId) { this.newRoomId = newRoomId; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
