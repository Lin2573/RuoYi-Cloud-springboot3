package com.ruoyi.system.hotel.service;

import java.util.List;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import com.ruoyi.common.core.exception.ServiceException;
import com.ruoyi.common.core.utils.StringUtils;
import com.ruoyi.system.hotel.domain.HotelGuest;
import com.ruoyi.system.hotel.mapper.HotelGuestMapper;

/**
 * 住客档案
 */
@Service
public class HotelGuestService
{
    @Autowired
    private HotelGuestMapper guestMapper;

    public List<HotelGuest> selectList(HotelGuest query)
    {
        return guestMapper.selectGuestList(query);
    }

    public HotelGuest selectById(Long guestId)
    {
        return guestMapper.selectGuestById(guestId);
    }

    public HotelGuest selectByUserId(Long userId)
    {
        return guestMapper.selectGuestByUserId(userId);
    }

    /** 个人中心：没有档案时自动创建空档案 */
    public HotelGuest getOrCreateByUserId(Long userId)
    {
        HotelGuest guest = guestMapper.selectGuestByUserId(userId);
        if (guest == null)
        {
            guest = new HotelGuest();
            guest.setUserId(userId);
            guest.setMemberLevel("normal");
            guest.setCreateBy(String.valueOf(userId));
            guestMapper.insertGuest(guest);
        }
        return guest;
    }

    /** 保存个人资料（姓名、手机号为必填） */
    public int saveProfile(Long userId, HotelGuest form)
    {
        if (StringUtils.isBlank(form.getRealName()))
        {
            throw new ServiceException("姓名不能为空");
        }
        if (StringUtils.isBlank(form.getPhone()))
        {
            throw new ServiceException("手机号不能为空");
        }
        HotelGuest guest = getOrCreateByUserId(userId);
        form.setGuestId(guest.getGuestId());
        form.setUserId(userId);
        form.setUpdateBy(String.valueOf(userId));
        return guestMapper.updateGuest(form);
    }

    public int update(HotelGuest guest)
    {
        return guestMapper.updateGuest(guest);
    }

    public int delete(Long[] guestIds)
    {
        return guestMapper.deleteGuestByIds(guestIds);
    }
}
