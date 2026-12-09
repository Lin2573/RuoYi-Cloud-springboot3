package com.ruoyi.system.hotel.controller;

import java.util.List;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import com.ruoyi.common.core.exception.ServiceException;
import com.ruoyi.common.core.web.controller.BaseController;
import com.ruoyi.common.core.web.domain.AjaxResult;
import com.ruoyi.common.core.web.page.TableDataInfo;
import com.ruoyi.common.log.annotation.Log;
import com.ruoyi.common.log.enums.BusinessType;
import com.ruoyi.common.security.annotation.RequiresPermissions;
import com.ruoyi.common.security.utils.SecurityUtils;
import com.ruoyi.system.hotel.domain.HotelOrder;
import com.ruoyi.system.hotel.domain.form.OrderCreateForm;
import com.ruoyi.system.hotel.service.HotelOrderService;

/**
 * 酒店订单
 */
@RestController
@RequestMapping("/hotel/order")
public class HotelOrderController extends BaseController
{
    @Autowired
    private HotelOrderService orderService;

    /** 管理端/前台订单列表 */
    @RequiresPermissions("hotel:order:list")
    @GetMapping("/list")
    public TableDataInfo list(HotelOrder order)
    {
        startPage();
        List<HotelOrder> list = orderService.selectList(order);
        return getDataTable(list);
    }

    /** 住客：我的订单 */
    @GetMapping("/my")
    public TableDataInfo myOrders(@RequestParam(required = false) String orderStatus)
    {
        startPage();
        List<HotelOrder> list = orderService.selectMyOrders(SecurityUtils.getUserId(), orderStatus);
        return getDataTable(list);
    }

    /** 住客：订单详情 */
    @GetMapping("/my/{orderNo}")
    public AjaxResult myOrderDetail(@PathVariable String orderNo)
    {
        HotelOrder order = orderService.selectByNo(orderNo);
        if (order == null)
        {
            throw new ServiceException("订单不存在");
        }
        if (!order.getUserId().equals(SecurityUtils.getUserId()))
        {
            throw new ServiceException("无权查看该订单");
        }
        return success(order);
    }

    /** 管理员：订单详情 */
    @RequiresPermissions("hotel:order:query")
    @GetMapping("/{orderId}")
    public AjaxResult getInfo(@PathVariable Long orderId)
    {
        return success(orderService.selectById(orderId));
    }

    /** 住客下单 */
    @PostMapping("/create")
    public AjaxResult create(@RequestBody OrderCreateForm form)
    {
        HotelOrder order = orderService.create(SecurityUtils.getUserId(), form);
        return success(order);
    }

    /** 住客取消自己的订单 */
    @PutMapping("/my/cancel/{orderId}")
    public AjaxResult cancelMyOrder(@PathVariable Long orderId)
    {
        HotelOrder order = orderService.selectById(orderId);
        if (order == null)
        {
            throw new ServiceException("订单不存在");
        }
        if (!order.getUserId().equals(SecurityUtils.getUserId()))
        {
            throw new ServiceException("无权操作该订单");
        }
        return toAjax(orderService.cancel(orderId, "住客取消"));
    }

    /** 前台/管理员取消订单 */
    @RequiresPermissions("hotel:order:cancel")
    @Log(title = "订单管理", businessType = BusinessType.UPDATE)
    @PutMapping("/cancel")
    public AjaxResult cancel(@RequestParam Long orderId, @RequestParam(required = false) String reason)
    {
        return toAjax(orderService.cancel(orderId, reason));
    }

    /** 管理员退款 */
    @RequiresPermissions("hotel:order:refund")
    @Log(title = "订单管理", businessType = BusinessType.UPDATE)
    @PutMapping("/refund/{orderId}")
    public AjaxResult refund(@PathVariable Long orderId)
    {
        return toAjax(orderService.refund(orderId));
    }

    /** 关闭超时未支付订单 */
    @RequiresPermissions("hotel:order:cancel")
    @PostMapping("/timeoutCancel")
    public AjaxResult timeoutCancel()
    {
        return success(orderService.timeoutCancel());
    }
}
