package com.ruoyi.system.hotel.domain.vo;

import java.math.BigDecimal;

/**
 * 入住率报表行
 */
public class OccupancyReportVo
{
    private String statDate;
    private Integer totalRooms;
    private Integer occupiedRooms;
    private BigDecimal rate;

    public String getStatDate() { return statDate; }
    public void setStatDate(String statDate) { this.statDate = statDate; }
    public Integer getTotalRooms() { return totalRooms; }
    public void setTotalRooms(Integer totalRooms) { this.totalRooms = totalRooms; }
    public Integer getOccupiedRooms() { return occupiedRooms; }
    public void setOccupiedRooms(Integer occupiedRooms) { this.occupiedRooms = occupiedRooms; }
    public BigDecimal getRate() { return rate; }
    public void setRate(BigDecimal rate) { this.rate = rate; }
}
