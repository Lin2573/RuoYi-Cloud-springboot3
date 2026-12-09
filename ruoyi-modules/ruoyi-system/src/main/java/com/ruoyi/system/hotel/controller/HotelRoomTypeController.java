package com.ruoyi.system.hotel.controller;

import java.util.Date;
import java.util.List;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import com.ruoyi.common.core.web.controller.BaseController;
import com.ruoyi.common.core.web.domain.AjaxResult;
import com.ruoyi.common.core.web.page.TableDataInfo;
import com.ruoyi.common.log.annotation.Log;
import com.ruoyi.common.log.enums.BusinessType;
import com.ruoyi.common.security.annotation.RequiresPermissions;
import com.ruoyi.common.security.utils.SecurityUtils;
import com.ruoyi.system.hotel.domain.HotelRoomType;
import com.ruoyi.system.hotel.service.HotelOrderService;
import com.ruoyi.system.hotel.service.HotelRoomTypeService;

/**
 * 房型管理
 */
@RestController
@RequestMapping("/hotel/roomType")
public class HotelRoomTypeController extends BaseController
{
    @Autowired
    private HotelRoomTypeService roomTypeService;

    @Autowired
    private HotelOrderService orderService;

    /** 管理端房型列表 */
    @RequiresPermissions("hotel:roomType:list")
    @GetMapping("/list")
    public TableDataInfo list(HotelRoomType roomType)
    {
        startPage();
        List<HotelRoomType> list = roomTypeService.selectList(roomType);
        return getDataTable(list);
    }

    /** 住客端：可预订房型 */
    @GetMapping("/booking")
    public AjaxResult booking()
    {
        return success(roomTypeService.selectEnabled());
    }

    /**
     * 住客与前台共用：按入住/离店日期查询各房型的可售间数与价格
     *
     * <p>登录即可访问（不加具体权限），因为住客需要在下单前看到余量与价格，
     * 前台也需要在值班时快速回答“某时间段还剩几间”。</p>
     */
    @GetMapping("/availability")
    public AjaxResult availability(
            @RequestParam @DateTimeFormat(pattern = "yyyy-MM-dd") Date checkInDate,
            @RequestParam @DateTimeFormat(pattern = "yyyy-MM-dd") Date checkOutDate)
    {
        return success(orderService.availability(checkInDate, checkOutDate));
    }

    @RequiresPermissions("hotel:roomType:query")
    @GetMapping("/{typeId}")
    public AjaxResult getInfo(@PathVariable Long typeId)
    {
        return success(roomTypeService.selectById(typeId));
    }

    @RequiresPermissions("hotel:roomType:add")
    @Log(title = "房型管理", businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult add(@Validated @RequestBody HotelRoomType roomType)
    {
        roomType.setCreateBy(SecurityUtils.getUsername());
        return toAjax(roomTypeService.insert(roomType));
    }

    @RequiresPermissions("hotel:roomType:edit")
    @Log(title = "房型管理", businessType = BusinessType.UPDATE)
    @PutMapping
    public AjaxResult edit(@Validated @RequestBody HotelRoomType roomType)
    {
        roomType.setUpdateBy(SecurityUtils.getUsername());
        return toAjax(roomTypeService.update(roomType));
    }

    @RequiresPermissions("hotel:roomType:remove")
    @Log(title = "房型管理", businessType = BusinessType.DELETE)
    @DeleteMapping("/{typeIds}")
    public AjaxResult remove(@PathVariable Long[] typeIds)
    {
        return toAjax(roomTypeService.delete(typeIds));
    }
}
