package com.ruoyi.system.hotel.domain.vo;

import java.math.BigDecimal;
import java.util.List;
import com.ruoyi.system.hotel.domain.HotelPriceCalendar;

/**
 * 房型可售情况（按入住/离店日期区间统计）
 *
 * <p>住客助手与前台助手共用：回答“某日期/时段有哪些房型、各剩几间、每晚上多少钱”。</p>
 *
 * <p>注意：本系统的可售间数是“房型级”口径（房间总数 - 该时段已支付预订/在住占用间数），
 * 下单不预占具体房间，房间在入住登记时才分配。因此这里不返回房间号。</p>
 */
public class HotelAvailabilityVo
{
    /** 房型 ID */
    private Long typeId;

    /** 房型名称 */
    private String typeName;

    /** 床型（字典 hotel_bed_type：1大床 2双床） */
    private String bedType;

    /** 面积（㎡） */
    private BigDecimal area;

    /** 每间可住人数 */
    private Integer maxOccupancy;

    /** 基准价 */
    private BigDecimal basePrice;

    /** 设施，逗号分隔 */
    private String facilities;

    /** 房型描述 */
    private String description;

    /** 封面图 */
    private String coverImage;

    /** 该房型房间总数 */
    private Integer totalRooms;

    /** 该时段已被占用间数（已支付预订 + 在住） */
    private Integer bookedRooms;

    /** 该时段可售间数 */
    private Integer availableRooms;

    /** 入住晚数 */
    private Integer nights;

    /** 单间该时段房费合计 */
    private BigDecimal totalPrice;

    /** 单间平均每晚价格（总价 / 晚数，仅供参考，逐日价格请查房价日历） */
    private BigDecimal avgNightlyPrice;

    public Long getTypeId() { return typeId; }
    public void setTypeId(Long typeId) { this.typeId = typeId; }
    public String getTypeName() { return typeName; }
    public void setTypeName(String typeName) { this.typeName = typeName; }
    public String getBedType() { return bedType; }
    public void setBedType(String bedType) { this.bedType = bedType; }
    public BigDecimal getArea() { return area; }
    public void setArea(BigDecimal area) { this.area = area; }
    public Integer getMaxOccupancy() { return maxOccupancy; }
    public void setMaxOccupancy(Integer maxOccupancy) { this.maxOccupancy = maxOccupancy; }
    public BigDecimal getBasePrice() { return basePrice; }
    public void setBasePrice(BigDecimal basePrice) { this.basePrice = basePrice; }
    public String getFacilities() { return facilities; }
    public void setFacilities(String facilities) { this.facilities = facilities; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getCoverImage() { return coverImage; }
    public void setCoverImage(String coverImage) { this.coverImage = coverImage; }
    public Integer getTotalRooms() { return totalRooms; }
    public void setTotalRooms(Integer totalRooms) { this.totalRooms = totalRooms; }
    public Integer getBookedRooms() { return bookedRooms; }
    public void setBookedRooms(Integer bookedRooms) { this.bookedRooms = bookedRooms; }
    public Integer getAvailableRooms() { return availableRooms; }
    public void setAvailableRooms(Integer availableRooms) { this.availableRooms = availableRooms; }
    public Integer getNights() { return nights; }
    public void setNights(Integer nights) { this.nights = nights; }
    public BigDecimal getTotalPrice() { return totalPrice; }
    public void setTotalPrice(BigDecimal totalPrice) { this.totalPrice = totalPrice; }
    public BigDecimal getAvgNightlyPrice() { return avgNightlyPrice; }
    public void setAvgNightlyPrice(BigDecimal avgNightlyPrice) { this.avgNightlyPrice = avgNightlyPrice; }

    private BigDecimal avgScore;
    private List<HotelPriceCalendar> dailyPrices;

    public BigDecimal getAvgScore() { return avgScore; }
    public void setAvgScore(BigDecimal avgScore) { this.avgScore = avgScore; }
    public List<HotelPriceCalendar> getDailyPrices() { return dailyPrices; }
    public void setDailyPrices(List<HotelPriceCalendar> dailyPrices) { this.dailyPrices = dailyPrices; }
}
