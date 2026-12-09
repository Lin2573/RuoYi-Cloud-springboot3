package com.ruoyi.system.hotel.controller;

import java.util.Date;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import com.ruoyi.common.core.web.controller.BaseController;
import com.ruoyi.common.core.web.domain.AjaxResult;
import com.ruoyi.common.log.annotation.Log;
import com.ruoyi.common.log.enums.BusinessType;
import com.ruoyi.common.security.annotation.RequiresPermissions;
import com.ruoyi.system.hotel.domain.HotelPriceCalendar;
import com.ruoyi.system.hotel.service.HotelPriceService;

/**
 * 房价日历
 */
@RestController
@RequestMapping("/hotel/price")
public class HotelPriceController extends BaseController
{
    @Autowired
    private HotelPriceService priceService;

    /** 房型房价日历（住客与管理员共用） */
    @GetMapping("/calendar")
    public AjaxResult calendar(@RequestParam Long typeId,
            @RequestParam @DateTimeFormat(pattern = "yyyy-MM-dd") Date startDate,
            @RequestParam @DateTimeFormat(pattern = "yyyy-MM-dd") Date endDate)
    {
        return success(priceService.selectCalendar(typeId, startDate, endDate));
    }

    /** 按基准价 + 策略重算房价 */
    @RequiresPermissions("hotel:price:generate")
    @Log(title = "房价日历", businessType = BusinessType.UPDATE)
    @PostMapping("/generate")
    public AjaxResult generate(@RequestParam Long typeId,
            @RequestParam @DateTimeFormat(pattern = "yyyy-MM-dd") Date startDate,
            @RequestParam @DateTimeFormat(pattern = "yyyy-MM-dd") Date endDate)
    {
        return success(priceService.generate(typeId, startDate, endDate));
    }

    /** 手工设置某天房价 */
    @RequiresPermissions("hotel:price:edit")
    @Log(title = "房价日历", businessType = BusinessType.UPDATE)
    @PutMapping("/set")
    public AjaxResult setPrice(@RequestBody HotelPriceCalendar calendar)
    {
        return toAjax(priceService.setPrice(calendar.getTypeId(), calendar.getPriceDate(), calendar.getPrice()));
    }
}
