package com.ruoyi.system.hotel.controller;

import java.util.Date;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import com.ruoyi.common.core.web.controller.BaseController;
import com.ruoyi.common.core.web.domain.AjaxResult;
import com.ruoyi.common.security.annotation.RequiresPermissions;
import com.ruoyi.system.hotel.service.HotelReportService;

/**
 * 报表统计
 */
@RestController
@RequestMapping("/hotel/report")
public class HotelReportController extends BaseController
{
    @Autowired
    private HotelReportService reportService;

    /** 营收报表 */
    @RequiresPermissions("hotel:report:view")
    @GetMapping("/revenue")
    public AjaxResult revenue(@RequestParam @DateTimeFormat(pattern = "yyyy-MM-dd") Date begin,
            @RequestParam @DateTimeFormat(pattern = "yyyy-MM-dd") Date end)
    {
        return success(reportService.revenue(begin, end));
    }

    /** 入住率报表 */
    @RequiresPermissions("hotel:report:view")
    @GetMapping("/occupancy")
    public AjaxResult occupancy(@RequestParam @DateTimeFormat(pattern = "yyyy-MM-dd") Date begin,
            @RequestParam @DateTimeFormat(pattern = "yyyy-MM-dd") Date end)
    {
        return success(reportService.occupancy(begin, end));
    }

    @RequiresPermissions("hotel:report:view")
    @GetMapping("/dashboard")
    public AjaxResult dashboard(@RequestParam @DateTimeFormat(pattern = "yyyy-MM-dd") Date begin,
            @RequestParam @DateTimeFormat(pattern = "yyyy-MM-dd") Date end)
    {
        return success(reportService.dashboard(begin, end));
    }

    /** 首页概览：今日营收、在住、待入住、入住率 */
    @RequiresPermissions("hotel:report:view")
    @GetMapping("/summary")
    public AjaxResult summary()
    {
        return success(reportService.summary());
    }
}
