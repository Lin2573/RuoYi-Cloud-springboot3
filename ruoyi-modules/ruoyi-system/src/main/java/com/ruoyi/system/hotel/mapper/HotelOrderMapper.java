package com.ruoyi.system.hotel.mapper;

import java.math.BigDecimal;
import java.util.Date;
import java.util.List;
import org.apache.ibatis.annotations.Param;
import com.ruoyi.system.hotel.domain.HotelOrder;

/**
 * 订单 Mapper
 */
public interface HotelOrderMapper
{
    List<HotelOrder> selectOrderList(HotelOrder query);

    HotelOrder selectOrderById(Long orderId);

    HotelOrder selectOrderByNo(String orderNo);

    int insertOrder(HotelOrder order);

    int updateOrder(HotelOrder order);

    int updateOrderStatus(@Param("orderId") Long orderId, @Param("orderStatus") String orderStatus);

    int markPaid(@Param("orderId") Long orderId, @Param("payType") String payType,
            @Param("tradeNo") String tradeNo, @Param("payAmount") BigDecimal payAmount,
            @Param("payTime") Date payTime);

    /** 统计某房型在 [checkInDate, checkOutDate) 区间内已占用房间数（已支付/已入住） */
    int countBookedRooms(@Param("typeId") Long typeId, @Param("checkInDate") String checkInDate,
            @Param("checkOutDate") String checkOutDate);

    /** 超时未支付订单 */
    List<HotelOrder> selectTimeoutOrders(@Param("deadline") Date deadline);

    /** 营收报表 */
    List<java.util.Map<String, Object>> selectRevenueReport(@Param("begin") String begin, @Param("end") String end);

    List<java.util.Map<String, Object>> selectDashboard(@Param("begin") String begin, @Param("end") String end);

    java.util.Map<String, Object> selectCurrentCounts();
}
