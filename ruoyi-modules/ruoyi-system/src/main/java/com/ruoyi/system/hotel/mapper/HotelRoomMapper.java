package com.ruoyi.system.hotel.mapper;

import java.util.List;
import org.apache.ibatis.annotations.Param;
import com.ruoyi.system.hotel.domain.HotelRoom;

/**
 * 房间 Mapper
 */
public interface HotelRoomMapper
{
    List<HotelRoom> selectRoomList(HotelRoom room);

    HotelRoom selectRoomById(Long roomId);

    HotelRoom selectRoomByNo(String roomNo);

    int insertRoom(HotelRoom room);

    int updateRoom(HotelRoom room);

    int deleteRoomByIds(Long[] roomIds);

    int changeRoomStatus(@Param("roomId") Long roomId, @Param("expected") String expected,
            @Param("status") String status);

    int updateRoomStatus(@Param("roomId") Long roomId, @Param("status") String status);

    /** 房态图：房间 + 在住客人 + 预计退房时间 */
    List<HotelRoom> selectStatusBoard();

    /** 某房型下空闲房间 */
    List<HotelRoom> selectAvailableRooms(@Param("typeId") Long typeId);

    int countByTypeId(Long typeId);

    int countAll();
}
