package com.ruoyi.system.hotel.domain;

import java.math.BigDecimal;
import java.util.Date;
import com.fasterxml.jackson.annotation.JsonFormat;

/**
 * 酒店房价日历对象 hotel_price_calendar
 */
public class HotelPriceCalendar
{
    private Long priceId;
    private Long typeId;

    @JsonFormat(pattern = "yyyy-MM-dd")
    private Date priceDate;

    private BigDecimal price;
    private String source;
    private Date createTime;
    private Date updateTime;

    /** 非表字段 */
    private String typeName;

    public Long getPriceId() { return priceId; }
    public void setPriceId(Long priceId) { this.priceId = priceId; }
    public Long getTypeId() { return typeId; }
    public void setTypeId(Long typeId) { this.typeId = typeId; }
    public Date getPriceDate() { return priceDate; }
    public void setPriceDate(Date priceDate) { this.priceDate = priceDate; }
    public BigDecimal getPrice() { return price; }
    public void setPrice(BigDecimal price) { this.price = price; }
    public String getSource() { return source; }
    public void setSource(String source) { this.source = source; }
    public Date getCreateTime() { return createTime; }
    public void setCreateTime(Date createTime) { this.createTime = createTime; }
    public Date getUpdateTime() { return updateTime; }
    public void setUpdateTime(Date updateTime) { this.updateTime = updateTime; }
    public String getTypeName() { return typeName; }
    public void setTypeName(String typeName) { this.typeName = typeName; }
}
