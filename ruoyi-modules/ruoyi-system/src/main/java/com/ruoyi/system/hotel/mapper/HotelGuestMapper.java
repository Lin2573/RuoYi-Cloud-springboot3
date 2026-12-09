package com.ruoyi.system.hotel.mapper;

import java.util.List;
import com.ruoyi.system.hotel.domain.HotelGuest;

/**
 * 住客档案 Mapper
 */
public interface HotelGuestMapper
{
    List<HotelGuest> selectGuestList(HotelGuest guest);

    HotelGuest selectGuestById(Long guestId);

    HotelGuest selectGuestByUserId(Long userId);

    int insertGuest(HotelGuest guest);

    int updateGuest(HotelGuest guest);

    int deleteGuestByIds(Long[] guestIds);
}
