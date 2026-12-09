package com.ruoyi.system.hotel.mapper;

import com.ruoyi.system.hotel.domain.HotelPayment;

/**
 * 支付流水 Mapper
 */
public interface HotelPaymentMapper
{
    int insertPayment(HotelPayment payment);

    HotelPayment selectPaymentByPayNo(String payNo);

    HotelPayment selectPaymentByOrderId(Long orderId);

    int updatePayment(HotelPayment payment);
}
