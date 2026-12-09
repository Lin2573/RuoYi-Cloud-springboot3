package com.ruoyi.system.hotel.controller;

import java.util.Map;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import com.ruoyi.common.core.web.controller.BaseController;
import com.ruoyi.common.core.web.domain.AjaxResult;
import com.ruoyi.common.security.utils.SecurityUtils;
import com.ruoyi.system.hotel.service.HotelPayService;

/**
 * 支付：mock 模拟 / 支付宝沙箱
 */
@RestController
@RequestMapping("/hotel/pay")
public class HotelPayController extends BaseController
{
    @Autowired
    private HotelPayService payService;

    /** 发起支付 */
    @PostMapping("/create")
    public AjaxResult create(@RequestParam String orderNo)
    {
        return success(payService.createPay(orderNo, SecurityUtils.getUserId()));
    }

    /** 模拟支付成功 */
    @PostMapping("/mock/{payNo}/success")
    public AjaxResult mockSuccess(@PathVariable String payNo)
    {
        return success(payService.mockConfirm(payNo, true, SecurityUtils.getUserId()));
    }

    /** 模拟支付失败 */
    @PostMapping("/mock/{payNo}/fail")
    public AjaxResult mockFail(@PathVariable String payNo)
    {
        return success(payService.mockConfirm(payNo, false, SecurityUtils.getUserId()));
    }

    /** 查询支付/订单状态 */
    @GetMapping("/status/{orderNo}")
    public AjaxResult status(@PathVariable String orderNo)
    {
        return success(payService.queryStatus(orderNo, SecurityUtils.getUserId()));
    }

    /**
     * 支付宝异步通知（支付宝服务器回调，无登录态）
     * 本地联调时把 notifyUrl 配成直连地址：http://127.0.0.1:9201/hotel/pay/notify
     */
    @PostMapping("/notify")
    public String notify(@RequestParam Map<String, String> params)
    {
        return payService.alipayNotify(params);
    }
}
