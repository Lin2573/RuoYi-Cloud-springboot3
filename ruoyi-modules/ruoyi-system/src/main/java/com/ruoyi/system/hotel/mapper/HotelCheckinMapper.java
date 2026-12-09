package com.ruoyi.system.hotel.mapper;

import java.util.Date;
import java.util.List;
import org.apache.ibatis.annotations.Param;
import com.ruoyi.system.hotel.domain.HotelCheckin;

/**
 * 入住记录 Mapper
 */
public interface HotelCheckinMapper
{
    List<HotelCheckin> selectCheckinList(HotelCheckin query);

    HotelCheckin selectCheckinById(Long checkinId);

    int insertCheckin(HotelCheckin checkin);

    int updateCheckin(HotelCheckin checkin);

    HotelCheckin selectActiveByRoomId(Long roomId);

    /** 指定时间区间内仍然在住的记录（用于入住率统计） */
    List<HotelCheckin> selectCheckinBetween(@Param("begin") Date begin, @Param("end") Date end);

    List<HotelCheckin> selectByUserId(Long userId);
}
