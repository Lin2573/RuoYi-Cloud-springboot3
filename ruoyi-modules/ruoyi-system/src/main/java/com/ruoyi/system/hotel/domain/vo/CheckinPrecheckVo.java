package com.ruoyi.system.hotel.domain.vo;

import java.util.Date;
import java.util.List;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.ruoyi.system.hotel.domain.HotelRoom;

/**
 * 入住预检结果
 *
 * <p>只读校验，不产生任何写操作。前台助手先用它回答“这单能不能办、为什么不能办”，
 * 避免点了入住登记才报错。</p>
 */
public class CheckinPrecheckVo
{
    /** 是否可办理入住 */
    private Boolean canCheckIn;

    /** 不可办理的原因（可办理时为 null） */
    private String reason;

    private Long orderId;
    private String orderNo;
    private String contactName;
    private String contactPhone;

    private Long typeId;
    private String typeName;

    @JsonFormat(pattern = "yyyy-MM-dd")
    private Date checkInDate;

    @JsonFormat(pattern = "yyyy-MM-dd")
    private Date checkOutDate;

    /** 订单间数 */
    private Integer roomCount;

    /** 支付状态：0待支付 1已支付 2已退款 */
    private String payStatus;

    /** 订单状态：0待支付 1待入住 2已入住 3已退房 4已取消 5已超时 */
    private String orderStatus;

    /** 该房型当前空闲房间数 */
    private Integer availableRoomCount;

    /** 该房型当前空闲房间列表（可直接用于办理入住选房） */
    private List<HotelRoom> availableRooms;

    public Boolean getCanCheckIn() { return canCheckIn; }
    public void setCanCheckIn(Boolean canCheckIn) { this.canCheckIn = canCheckIn; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
    public Long getOrderId() { return orderId; }
    public void setOrderId(Long orderId) { this.orderId = orderId; }
    public String getOrderNo() { return orderNo; }
    public void setOrderNo(String orderNo) { this.orderNo = orderNo; }
    public String getContactName() { return contactName; }
    public void setContactName(String contactName) { this.contactName = contactName; }
    public String getContactPhone() { return contactPhone; }
    public void setContactPhone(String contactPhone) { this.contactPhone = contactPhone; }
    public Long getTypeId() { return typeId; }
    public void setTypeId(Long typeId) { this.typeId = typeId; }
    public String getTypeName() { return typeName; }
    public void setTypeName(String typeName) { this.typeName = typeName; }
    public Date getCheckInDate() { return checkInDate; }
    public void setCheckInDate(Date checkInDate) { this.checkInDate = checkInDate; }
    public Date getCheckOutDate() { return checkOutDate; }
    public void setCheckOutDate(Date checkOutDate) { this.checkOutDate = checkOutDate; }
    public Integer getRoomCount() { return roomCount; }
    public void setRoomCount(Integer roomCount) { this.roomCount = roomCount; }
    public String getPayStatus() { return payStatus; }
    public void setPayStatus(String payStatus) { this.payStatus = payStatus; }
    public String getOrderStatus() { return orderStatus; }
    public void setOrderStatus(String orderStatus) { this.orderStatus = orderStatus; }
    public Integer getAvailableRoomCount() { return availableRoomCount; }
    public void setAvailableRoomCount(Integer availableRoomCount) { this.availableRoomCount = availableRoomCount; }
    public List<HotelRoom> getAvailableRooms() { return availableRooms; }
    public void setAvailableRooms(List<HotelRoom> availableRooms) { this.availableRooms = availableRooms; }
}