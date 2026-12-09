package com.ruoyi.system.hotel.controller;

import java.util.List;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import com.ruoyi.common.core.web.controller.BaseController;
import com.ruoyi.common.core.web.domain.AjaxResult;
import com.ruoyi.common.core.web.page.TableDataInfo;
import com.ruoyi.common.log.annotation.Log;
import com.ruoyi.common.log.enums.BusinessType;
import com.ruoyi.common.security.annotation.RequiresPermissions;
import com.ruoyi.common.security.utils.SecurityUtils;
import com.ruoyi.system.hotel.domain.HotelGuest;
import com.ruoyi.system.hotel.service.HotelGuestService;

/**
 * 住客档案 / 个人中心
 */
@RestController
@RequestMapping("/hotel/guest")
public class HotelGuestController extends BaseController
{
    @Autowired
    private HotelGuestService guestService;

    /** 住客：我的资料 */
    @GetMapping("/profile")
    public AjaxResult profile()
    {
        return success(guestService.getOrCreateByUserId(SecurityUtils.getUserId()));
    }

    /** 住客：保存资料 */
    @PutMapping("/profile")
    public AjaxResult saveProfile(@RequestBody HotelGuest guest)
    {
        return toAjax(guestService.saveProfile(SecurityUtils.getUserId(), guest));
    }

    /** 前台：住客列表 */
    @RequiresPermissions("hotel:guest:list")
    @GetMapping("/list")
    public TableDataInfo list(HotelGuest guest)
    {
        startPage();
        List<HotelGuest> list = guestService.selectList(guest);
        return getDataTable(list);
    }

    @RequiresPermissions("hotel:guest:query")
    @GetMapping("/{guestId}")
    public AjaxResult getInfo(@PathVariable Long guestId)
    {
        return success(guestService.selectById(guestId));
    }

    @RequiresPermissions("hotel:guest:edit")
    @Log(title = "住客管理", businessType = BusinessType.UPDATE)
    @PutMapping
    public AjaxResult edit(@RequestBody HotelGuest guest)
    {
        guest.setUpdateBy(SecurityUtils.getUsername());
        return toAjax(guestService.update(guest));
    }
}
