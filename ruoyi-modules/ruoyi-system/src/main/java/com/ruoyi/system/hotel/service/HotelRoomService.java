package com.ruoyi.system.hotel.service;

import java.util.List;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import com.ruoyi.common.core.exception.ServiceException;
import com.ruoyi.system.hotel.domain.HotelRoom;
import com.ruoyi.system.hotel.mapper.HotelRoomMapper;

/**
 * 房间管理 / 房态图
 */
@Service
public class HotelRoomService
{
    @Autowired
    private HotelRoomMapper roomMapper;

    public List<HotelRoom> selectList(HotelRoom query)
    {
        return roomMapper.selectRoomList(query);
    }

    public HotelRoom selectById(Long roomId)
    {
        return roomMapper.selectRoomById(roomId);
    }

    public int insert(HotelRoom room)
    {
        if (roomMapper.selectRoomByNo(room.getRoomNo()) != null)
        {
            throw new ServiceException("房间号已存在");
        }
        if (room.getStatus() == null)
        {
            room.setStatus("0");
        }
        return roomMapper.insertRoom(room);
    }

    public int update(HotelRoom room)
    {
        HotelRoom exist = roomMapper.selectRoomByNo(room.getRoomNo());
        if (exist != null && !exist.getRoomId().equals(room.getRoomId()))
        {
            throw new ServiceException("房间号已存在");
        }
        return roomMapper.updateRoom(room);
    }

    public int delete(Long[] roomIds)
    {
        return roomMapper.deleteRoomByIds(roomIds);
    }

    /** 修改房态（维修/清扫完成等） */
    public int updateStatus(Long roomId, String status)
    {
        HotelRoom room = roomMapper.selectRoomById(roomId);
        if (room == null)
        {
            throw new ServiceException("房间不存在");
        }
        if ("2".equals(room.getStatus()) && !"2".equals(status))
        {
            throw new ServiceException("房间在住中，请通过退房流程修改房态");
        }
        int changed = roomMapper.changeRoomStatus(roomId, room.getStatus(), status);
        if (changed == 0)
        {
            throw new ServiceException("房态已变化，请刷新后重试");
        }
        return changed;
    }

    /** 前台房态图 */
    public List<HotelRoom> statusBoard()
    {
        return roomMapper.selectStatusBoard();
    }

    /** 某房型空闲房间 */
    public List<HotelRoom> availableRooms(Long typeId)
    {
        return roomMapper.selectAvailableRooms(typeId);
    }
}
