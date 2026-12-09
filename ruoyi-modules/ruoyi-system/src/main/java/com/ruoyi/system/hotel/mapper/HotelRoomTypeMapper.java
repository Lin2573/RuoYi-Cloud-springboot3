package com.ruoyi.system.hotel.mapper;

import java.util.List;
import com.ruoyi.system.hotel.domain.HotelRoomType;

/**
 * 房型 Mapper
 */
public interface HotelRoomTypeMapper
{
    List<HotelRoomType> selectRoomTypeList(HotelRoomType roomType);

    HotelRoomType selectRoomTypeById(Long typeId);

    HotelRoomType selectRoomTypeByName(String typeName);

    int insertRoomType(HotelRoomType roomType);

    int updateRoomType(HotelRoomType roomType);

    int deleteRoomTypeByIds(Long[] typeIds);

    int countRoomByTypeId(Long typeId);
}
