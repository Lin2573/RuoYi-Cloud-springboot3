package com.ruoyi.system.hotel.service;

import java.math.BigDecimal;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;
import java.util.TreeMap;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.ruoyi.common.core.exception.ServiceException;
import com.ruoyi.common.core.utils.StringUtils;
import com.ruoyi.system.hotel.config.HotelPayProperties;
import com.ruoyi.system.hotel.domain.HotelOrder;
import com.ruoyi.system.hotel.domain.HotelPayment;
import com.ruoyi.system.hotel.mapper.HotelOrderMapper;
import com.ruoyi.system.hotel.mapper.HotelPaymentMapper;
import com.ruoyi.system.hotel.util.AlipaySignUtils;
import com.ruoyi.system.hotel.util.HotelUtils;

/**
 * 支付：mock 本地模拟（默认）/ alipay 支付宝沙箱
 */
@Service
public class HotelPayService
{
    @Autowired
    private HotelOrderMapper orderMapper;

    @Autowired
    private HotelPaymentMapper paymentMapper;

    @Autowired
    private HotelOrderService orderService;

    @Autowired
    private HotelPayProperties payProperties;

    /**
     * 发起支付：返回 { mode, payNo, orderNo, amount, payUrl }
     * mock 模式下由前端调用 /hotel/pay/mock/{payNo}/success 模拟支付成功
     */
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> createPay(String orderNo, Long userId)
    {
        HotelOrder order = orderMapper.selectOrderByNo(orderNo);
        if (order == null)
        {
            throw new ServiceException("订单不存在");
        }
        if (!order.getUserId().equals(userId))
        {
            throw new ServiceException("无权操作该订单");
        }
        if (!"0".equals(order.getPayStatus()))
        {
            throw new ServiceException("订单已支付或已退款");
        }
        if (!"0".equals(order.getOrderStatus()))
        {
            throw new ServiceException("订单当前状态不可支付");
        }

        HotelPayment payment = paymentMapper.selectPaymentByOrderId(order.getOrderId());
        if (payment == null || !"0".equals(payment.getStatus()))
        {
            payment = new HotelPayment();
            payment.setPayNo(HotelUtils.payNo());
            payment.setOrderId(order.getOrderId());
            payment.setOrderNo(order.getOrderNo());
            payment.setPayType(payProperties.getMode());
            payment.setAmount(order.getPayAmount());
            payment.setStatus("0");
            payment.setTradeNo("");
            payment.setNotifyContent("");
            paymentMapper.insertPayment(payment);
        }

        Map<String, Object> result = new HashMap<>();
        result.put("orderNo", order.getOrderNo());
        result.put("payNo", payment.getPayNo());
        result.put("amount", payment.getAmount());
        result.put("mode", payProperties.getMode());
        if ("alipay".equalsIgnoreCase(payProperties.getMode()))
        {
            result.put("payUrl", buildAlipayPageUrl(order, payment));
        }
        else
        {
            result.put("payUrl", "");
            result.put("tip", "当前为本地模拟支付，调用 /hotel/pay/mock/{payNo}/success 即可标记支付成功");
        }
        return result;
    }

    /** 模拟支付结果（success=true 成功，false 失败） */
    @Transactional(rollbackFor = Exception.class)
    public HotelOrder mockConfirm(String payNo, boolean success, Long userId)
    {
        HotelPayment payment = paymentMapper.selectPaymentByPayNo(payNo);
        if (payment == null)
        {
            throw new ServiceException("支付单不存在");
        }
        HotelOrder order = orderMapper.selectOrderById(payment.getOrderId());
        if (order == null)
        {
            throw new ServiceException("订单不存在");
        }
        if (userId != null && !order.getUserId().equals(userId))
        {
            throw new ServiceException("无权操作该订单");
        }
        if (success)
        {
            if (!"1".equals(payment.getStatus()))
            {
                HotelPayment update = new HotelPayment();
                update.setPaymentId(payment.getPaymentId());
                update.setStatus("1");
                update.setTradeNo("MOCK" + System.currentTimeMillis());
                update.setPayTime(new Date());
                update.setNotifyContent("mock pay success");
                paymentMapper.updatePayment(update);
                orderService.markPaid(order.getOrderId(), "mock", update.getTradeNo(), payment.getAmount());
            }
        }
        else
        {
            HotelPayment update = new HotelPayment();
            update.setPaymentId(payment.getPaymentId());
            update.setStatus("2");
            update.setNotifyContent("mock pay fail");
            paymentMapper.updatePayment(update);
        }
        return orderMapper.selectOrderByNo(order.getOrderNo());
    }

    /** 支付宝异步通知：验签后更新订单（返回 success 告知支付宝不要再重试） */
    @Transactional(rollbackFor = Exception.class)
    public String alipayNotify(Map<String, String> params)
    {
        if (!AlipaySignUtils.verify(params, payProperties.getPublicKey()))
        {
            return "failure";
        }
        String payNo = params.get("out_trade_no");
        String tradeStatus = params.get("trade_status");
        if (!"TRADE_SUCCESS".equals(tradeStatus) && !"TRADE_FINISHED".equals(tradeStatus))
        {
            return "success";
        }
        HotelPayment payment = paymentMapper.selectPaymentByPayNo(payNo);
        if (payment == null)
        {
            return "failure";
        }
        if ("1".equals(payment.getStatus()))
        {
            return "success";
        }
        HotelPayment update = new HotelPayment();
        update.setPaymentId(payment.getPaymentId());
        update.setStatus("1");
        update.setTradeNo(params.get("trade_no"));
        update.setPayTime(new Date());
        update.setNotifyContent(String.valueOf(params));
        paymentMapper.updatePayment(update);

        HotelOrder order = orderMapper.selectOrderById(payment.getOrderId());
        if (order != null)
        {
            orderService.markPaid(order.getOrderId(), "alipay", params.get("trade_no"), payment.getAmount());
        }
        return "success";
    }

    /** 查询订单支付状态 */
    public HotelOrder queryStatus(String orderNo, Long userId)
    {
        HotelOrder order = orderMapper.selectOrderByNo(orderNo);
        if (order == null)
        {
            throw new ServiceException("订单不存在");
        }
        if (userId != null && !order.getUserId().equals(userId))
        {
            throw new ServiceException("无权查看该订单");
        }
        return order;
    }

    /** 组装支付宝电脑网站支付跳转地址（RSA2 签名） */
    private String buildAlipayPageUrl(HotelOrder order, HotelPayment payment)
    {
        if (StringUtils.isBlank(payProperties.getAppId()) || StringUtils.isBlank(payProperties.getPrivateKey()))
        {
            throw new ServiceException("未配置支付宝沙箱参数（hotel.pay.app-id / private-key）");
        }
        Map<String, String> params = new TreeMap<>();
        params.put("app_id", payProperties.getAppId());
        params.put("method", "alipay.trade.page.pay");
        params.put("format", "JSON");
        params.put("charset", "utf-8");
        params.put("sign_type", "RSA2");
        params.put("timestamp", new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(new Date()));
        params.put("version", "1.0");
        if (StringUtils.isNotBlank(payProperties.getNotifyUrl()))
        {
            params.put("notify_url", payProperties.getNotifyUrl());
        }
        if (StringUtils.isNotBlank(payProperties.getReturnUrl()))
        {
            params.put("return_url", payProperties.getReturnUrl());
        }
        BigDecimal amount = payment.getAmount();
        params.put("biz_content", "{\"out_trade_no\":\"" + payment.getPayNo() + "\",\"total_amount\":\""
                + amount.toPlainString() + "\",\"subject\":\"酒店订单 " + order.getOrderNo()
                + "\",\"product_code\":\"FAST_INSTANT_TRADE_PAY\"}");
        try
        {
            String sign = AlipaySignUtils.sign(params, payProperties.getPrivateKey());
            StringBuilder url = new StringBuilder(payProperties.getGateway()).append('?');
            for (Map.Entry<String, String> entry : params.entrySet())
            {
                url.append(entry.getKey()).append('=')
                        .append(URLEncoder.encode(entry.getValue(), StandardCharsets.UTF_8)).append('&');
            }
            url.append("sign=").append(URLEncoder.encode(sign, StandardCharsets.UTF_8));
            return url.toString();
        }
        catch (Exception e)
        {
            throw new ServiceException("生成支付宝支付链接失败：" + e.getMessage());
        }
    }
}
