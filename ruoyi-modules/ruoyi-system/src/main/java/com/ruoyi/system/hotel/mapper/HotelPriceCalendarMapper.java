package com.ruoyi.system.hotel.mapper;

import java.util.Date;
import java.util.List;
import org.apache.ibatis.annotations.Param;
import com.ruoyi.system.hotel.domain.HotelPriceCalendar;

/**
 * 房价日历 Mapper
 */
public interface HotelPriceCalendarMapper
{
    List<HotelPriceCalendar> selectPriceList(@Param("typeId") Long typeId, @Param("startDate") Date startDate,
            @Param("endDate") Date endDate);

    HotelPriceCalendar selectPrice(@Param("typeId") Long typeId, @Param("priceDate") Date priceDate);

    int savePrice(HotelPriceCalendar price);

    int deletePriceRange(@Param("typeId") Long typeId, @Param("startDate") Date startDate,
            @Param("endDate") Date endDate);
}
