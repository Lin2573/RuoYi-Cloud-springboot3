package com.ruoyi.system.hotel.domain.vo;

import java.math.BigDecimal;
import java.util.List;
import com.ruoyi.system.hotel.domain.HotelPriceCalendar;

/**
 * 房型房价日历视图
 */
public class PriceCalendarVo
{
    private Long typeId;
    private String typeName;
    private BigDecimal basePrice;
    private List<HotelPriceCalendar> prices;

    public Long getTypeId() { return typeId; }
    public void setTypeId(Long typeId) { this.typeId = typeId; }
    public String getTypeName() { return typeName; }
    public void setTypeName(String typeName) { this.typeName = typeName; }
    public BigDecimal getBasePrice() { return basePrice; }
    public void setBasePrice(BigDecimal basePrice) { this.basePrice = basePrice; }
    public List<HotelPriceCalendar> getPrices() { return prices; }
    public void setPrices(List<HotelPriceCalendar> prices) { this.prices = prices; }
}
