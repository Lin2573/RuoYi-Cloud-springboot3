package com.ruoyi.system.hotel.controller;

import java.util.List;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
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
import com.ruoyi.system.hotel.domain.HotelCheckin;
import com.ruoyi.system.hotel.domain.form.CheckinForm;
import com.ruoyi.system.hotel.domain.form.CheckoutForm;
import com.ruoyi.system.hotel.domain.form.ExtendForm;
import com.ruoyi.system.hotel.domain.form.RoomChangeForm;
import com.ruoyi.system.hotel.service.HotelCheckinService;

/**
 * 前台：入住登记 / 换房 / 续住 / 退房
 */
@RestController
@RequestMapping("/hotel/checkin")
public class HotelCheckinController extends BaseController
{
    @Autowired
    private HotelCheckinService checkinService;

    @RequiresPermissions("hotel:checkin:list")
    @GetMapping("/list")
    public TableDataInfo list(HotelCheckin checkin)
    {
        startPage();
        List<HotelCheckin> list = checkinService.selectList(checkin);
        return getDataTable(list);
    }

    /** 住客：我的入住记录 */
    @GetMapping("/my")
    public AjaxResult myCheckins()
    {
        return success(checkinService.selectByUserId(SecurityUtils.getUserId()));
    }

    @RequiresPermissions("hotel:checkin:list")
    @GetMapping("/{checkinId}")
    public AjaxResult getInfo(@PathVariable Long checkinId)
    {
        return success(checkinService.selectById(checkinId));
    }

    /** 换房/续住历史 */
    @RequiresPermissions("hotel:checkin:list")
    @GetMapping("/changes/{checkinId}")
    public AjaxResult changes(@PathVariable Long checkinId)
    {
        return success(checkinService.selectChanges(checkinId));
    }

    /**
     * 入住预检：只读校验订单能否办理入住，并返回该房型当前可分配的空闲房间。
     * 前台助手用它回答“这单能不能办、为什么不能办”。
     */
    @RequiresPermissions("hotel:checkin:list")
    @GetMapping("/precheck/{orderId}")
    public AjaxResult precheck(@PathVariable Long orderId)
    {
        return success(checkinService.precheck(orderId));
    }

    /** 入住登记 */
    @RequiresPermissions("hotel:checkin:add")
    @Log(title = "入住登记", businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult checkIn(@RequestBody CheckinForm form)
    {
        return success(checkinService.checkIn(form));
    }

    /** 换房 */
    @RequiresPermissions("hotel:checkin:change")
    @Log(title = "换房", businessType = BusinessType.UPDATE)
    @PutMapping("/changeRoom")
    public AjaxResult changeRoom(@RequestBody RoomChangeForm form)
    {
        return success(checkinService.changeRoom(form));
    }

    /** 续住 */
    @RequiresPermissions("hotel:checkin:extend")
    @Log(title = "续住", businessType = BusinessType.UPDATE)
    @PutMapping("/extend")
    public AjaxResult extend(@RequestBody ExtendForm form)
    {
        return success(checkinService.extend(form));
    }

    /** 退房结账 */
    @RequiresPermissions("hotel:checkin:checkout")
    @Log(title = "退房结账", businessType = BusinessType.UPDATE)
    @PutMapping("/checkout")
    public AjaxResult checkout(@RequestBody CheckoutForm form)
    {
        return success(checkinService.checkout(form));
    }
}
