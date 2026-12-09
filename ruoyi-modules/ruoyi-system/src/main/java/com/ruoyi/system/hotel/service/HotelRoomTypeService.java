package com.ruoyi.system.hotel.service;

import java.util.List;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import com.ruoyi.common.core.exception.ServiceException;
import com.ruoyi.common.core.utils.StringUtils;
import com.ruoyi.system.hotel.domain.HotelRoomType;
import com.ruoyi.system.hotel.mapper.HotelRoomMapper;
import com.ruoyi.system.hotel.mapper.HotelRoomTypeMapper;

/**
 * 房型管理
 */
@Service
public class HotelRoomTypeService
{
    @Autowired
    private HotelRoomTypeMapper roomTypeMapper;

    @Autowired
    private HotelRoomMapper roomMapper;

    public List<HotelRoomType> selectList(HotelRoomType query)
    {
        List<HotelRoomType> list = roomTypeMapper.selectRoomTypeList(query);
        for (HotelRoomType type : list)
        {
            type.setRoomCount(roomMapper.countByTypeId(type.getTypeId()));
        }
        return list;
    }

    public HotelRoomType selectById(Long typeId)
    {
        return roomTypeMapper.selectRoomTypeById(typeId);
    }

    /** 住客端：上架房型 */
    public List<HotelRoomType> selectEnabled()
    {
        HotelRoomType query = new HotelRoomType();
        query.setStatus("0");
        return selectList(query);
    }

    public boolean checkNameUnique(HotelRoomType type)
    {
        HotelRoomType exist = roomTypeMapper.selectRoomTypeByName(type.getTypeName());
        if (exist == null)
        {
            return true;
        }
        return exist.getTypeId().equals(type.getTypeId());
    }

    public int insert(HotelRoomType type)
    {
        if (StringUtils.isBlank(type.getTypeName()) || type.getBasePrice() == null)
        {
            throw new ServiceException("房型名称和基准价不能为空");
        }
        if (!checkNameUnique(type))
        {
            throw new ServiceException("房型名称已存在");
        }
        return roomTypeMapper.insertRoomType(type);
    }

    public int update(HotelRoomType type)
    {
        if (!checkNameUnique(type))
        {
            throw new ServiceException("房型名称已存在");
        }
        return roomTypeMapper.updateRoomType(type);
    }

    public int delete(Long[] typeIds)
    {
        for (Long typeId : typeIds)
        {
            if (roomTypeMapper.countRoomByTypeId(typeId) > 0)
            {
                throw new ServiceException("房型下还有房间，不能删除");
            }
        }
        return roomTypeMapper.deleteRoomTypeByIds(typeIds);
    }
}
