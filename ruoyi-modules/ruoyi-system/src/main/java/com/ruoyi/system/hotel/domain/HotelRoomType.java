package com.ruoyi.system.hotel.domain;

import java.math.BigDecimal;
import com.ruoyi.common.core.web.domain.BaseEntity;

/**
 * 酒店房型对象 hotel_room_type
 */
public class HotelRoomType extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    private Long typeId;
    private String typeName;
    private String typeCode;
    private String bedType;
    private BigDecimal area;
    private Integer maxOccupancy;
    private BigDecimal basePrice;
    private String facilities;
    private String coverImage;
    private String description;
    private Integer sort;
    private String status;
    private String delFlag;

    /** 非表字段：该房型房间总数 */
    private Integer roomCount;

    public Long getTypeId() { return typeId; }
    public void setTypeId(Long typeId) { this.typeId = typeId; }
    public String getTypeName() { return typeName; }
    public void setTypeName(String typeName) { this.typeName = typeName; }
    public String getTypeCode() { return typeCode; }
    public void setTypeCode(String typeCode) { this.typeCode = typeCode; }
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
    public String getCoverImage() { return coverImage; }
    public void setCoverImage(String coverImage) { this.coverImage = coverImage; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public Integer getSort() { return sort; }
    public void setSort(Integer sort) { this.sort = sort; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getDelFlag() { return delFlag; }
    public void setDelFlag(String delFlag) { this.delFlag = delFlag; }
    public Integer getRoomCount() { return roomCount; }
    public void setRoomCount(Integer roomCount) { this.roomCount = roomCount; }

    private java.math.BigDecimal avgScore;
    public java.math.BigDecimal getAvgScore() { return avgScore; }
    public void setAvgScore(java.math.BigDecimal avgScore) { this.avgScore = avgScore; }
}
