package com.ruoyi.system.hotel.mapper;

import java.util.List;
import com.ruoyi.system.hotel.domain.HotelStayChange;

/**
 * 换房/续住记录 Mapper
 */
public interface HotelStayChangeMapper
{
    int insertStayChange(HotelStayChange change);

    List<HotelStayChange> selectByCheckinId(Long checkinId);
}
