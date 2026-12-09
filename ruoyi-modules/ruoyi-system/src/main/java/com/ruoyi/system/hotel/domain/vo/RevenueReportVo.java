package com.ruoyi.system.hotel.domain.vo;

import java.math.BigDecimal;

/**
 * 营收报表行
 */
public class RevenueReportVo
{
    private String statDate;
    private Integer orderCount;
    private Integer roomNights;
    private BigDecimal amount;

    public String getStatDate() { return statDate; }
    public void setStatDate(String statDate) { this.statDate = statDate; }
    public Integer getOrderCount() { return orderCount; }
    public void setOrderCount(Integer orderCount) { this.orderCount = orderCount; }
    public Integer getRoomNights() { return roomNights; }
    public void setRoomNights(Integer roomNights) { this.roomNights = roomNights; }
    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }
}
