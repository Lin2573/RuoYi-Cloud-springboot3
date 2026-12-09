package com.ruoyi.system.hotel.service;

import java.math.BigDecimal;
import com.ruoyi.system.hotel.domain.HotelPriceCalendar;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.ruoyi.common.core.exception.ServiceException;
import com.ruoyi.common.core.utils.StringUtils;
import com.ruoyi.system.hotel.domain.HotelOrder;
import com.ruoyi.system.hotel.domain.HotelRoomType;
import com.ruoyi.system.hotel.domain.form.OrderCreateForm;
import com.ruoyi.system.hotel.domain.vo.HotelAvailabilityVo;
import com.ruoyi.system.hotel.mapper.HotelOrderMapper;
import com.ruoyi.system.hotel.mapper.HotelRoomMapper;
import com.ruoyi.system.hotel.mapper.HotelRoomTypeMapper;
import com.ruoyi.system.hotel.util.HotelUtils;

/**
 * 酒店订单
 */
@Service
public class HotelOrderService
{
    /** 待支付订单超时时间（分钟） */
    private static final int PAY_TIMEOUT_MINUTES = 30;

    @Autowired
    private HotelOrderMapper orderMapper;

    @Autowired
    private HotelRoomTypeMapper roomTypeMapper;

    @Autowired
    private HotelRoomMapper roomMapper;

    @Autowired
    private HotelPriceService priceService;

    public List<HotelOrder> selectList(HotelOrder query)
    {
        return orderMapper.selectOrderList(query);
    }

    public List<HotelOrder> selectMyOrders(Long userId)
    {
        return selectMyOrders(userId, null);
    }

    public List<HotelOrder> selectMyOrders(Long userId, String orderStatus)
    {
        HotelOrder query = new HotelOrder();
        query.setUserId(userId);
        query.setOrderStatus(orderStatus);
        return orderMapper.selectOrderList(query);
    }

    public HotelOrder selectById(Long orderId)
    {
        return orderMapper.selectOrderById(orderId);
    }

    public HotelOrder selectByNo(String orderNo)
    {
        return orderMapper.selectOrderByNo(orderNo);
    }

    /** 住客下单 */
    @Transactional(rollbackFor = Exception.class)
    public HotelOrder create(Long userId, OrderCreateForm form)
    {
        if (form.getTypeId() == null || form.getCheckInDate() == null || form.getCheckOutDate() == null)
        {
            throw new ServiceException("房型、入住日期、离店日期不能为空");
        }
        if (StringUtils.isBlank(form.getContactName()) || StringUtils.isBlank(form.getContactPhone()))
        {
            throw new ServiceException("联系人和联系电话不能为空");
        }
        LocalDate in = HotelUtils.toLocalDate(form.getCheckInDate());
        LocalDate out = HotelUtils.toLocalDate(form.getCheckOutDate());
        if (!out.isAfter(in))
        {
            throw new ServiceException("离店日期必须晚于入住日期");
        }
        if (in.isBefore(LocalDate.now()))
        {
            throw new ServiceException("入住日期不能早于今天");
        }
        HotelRoomType type = roomTypeMapper.selectRoomTypeById(form.getTypeId());
        if (type == null)
        {
            throw new ServiceException("房型不存在");
        }
        if (!"0".equals(type.getStatus()))
        {
            throw new ServiceException("该房型已下架");
        }
        int roomCount = form.getRoomCount() == null ? 1 : form.getRoomCount();
        int guestNum = form.getGuestNum() == null ? 1 : form.getGuestNum();
        if (roomCount <= 0 || guestNum <= 0)
        {
            throw new ServiceException("房间数和入住人数必须大于0");
        }
        int maxGuest = (type.getMaxOccupancy() == null ? 2 : type.getMaxOccupancy()) * roomCount;
        if (guestNum > maxGuest)
        {
            throw new ServiceException("该房型最多入住 " + maxGuest + " 人");
        }
        int available = countAvailable(form.getTypeId(), form.getCheckInDate(), form.getCheckOutDate());
        if (available < roomCount)
        {
            throw new ServiceException("该房型在所选日期仅剩 " + Math.max(available, 0) + " 间");
        }

        BigDecimal nightly = priceService.sumPrice(form.getTypeId(), form.getCheckInDate(), form.getCheckOutDate());
        BigDecimal total = nightly.multiply(new BigDecimal(roomCount)).setScale(2, RoundingMode.HALF_UP);

        HotelOrder order = new HotelOrder();
        order.setOrderNo(HotelUtils.orderNo());
        order.setUserId(userId);
        order.setTypeId(form.getTypeId());
        order.setCheckInDate(HotelUtils.toSqlDate(in));
        order.setCheckOutDate(HotelUtils.toSqlDate(out));
        order.setNights((int) (out.toEpochDay() - in.toEpochDay()));
        order.setRoomCount(roomCount);
        order.setGuestNum(guestNum);
        order.setContactName(form.getContactName());
        order.setContactPhone(form.getContactPhone());
        order.setTotalAmount(total);
        order.setPayAmount(total);
        order.setPayStatus("0");
        order.setOrderStatus("0");
        order.setRemark(form.getRemark());
        order.setCreateBy(String.valueOf(userId));
        orderMapper.insertOrder(order);
        return order;
    }

    /** 可售房间数 = 房间总数 - 已占用的预订/在住 */
    public int countAvailable(Long typeId, Date checkIn, Date checkOut)
    {
        int total = roomMapper.countByTypeId(typeId);
        int booked = orderMapper.countBookedRooms(typeId, HotelUtils.format(checkIn), HotelUtils.format(checkOut));
        return total - booked;
    }

    /**
     * 按入住/离店日期统计各上架房型的可售间数与价格。
     *
     * <p>住客助手与前台助手共用：回答“某日期/时段有哪些房型、各剩几间、每晚多少钱”。</p>
     *
     * <p>口径与下单校验保持一致（{@link #countAvailable}）：
     * 可售间数 = 房型房间总数 - 该时段已支付预订/在住的占用间数。
     * 本系统下单不预占具体房间，所以这里不返回房间号。</p>
     */
    public List<HotelAvailabilityVo> availability(Date checkInDate, Date checkOutDate)
    {
        LocalDate in = HotelUtils.toLocalDate(checkInDate);
        LocalDate out = HotelUtils.toLocalDate(checkOutDate);
        if (in == null || out == null)
        {
            throw new ServiceException("入住日期和离店日期不能为空");
        }
        if (!out.isAfter(in))
        {
            throw new ServiceException("离店日期必须晚于入住日期");
        }
        if (in.isBefore(LocalDate.now()))
        {
            throw new ServiceException("入住日期不能早于今天");
        }
        int nights = (int) (out.toEpochDay() - in.toEpochDay());
        String inStr = HotelUtils.format(checkInDate);
        String outStr = HotelUtils.format(checkOutDate);

        HotelRoomType query = new HotelRoomType();
        query.setStatus("0");
        List<HotelRoomType> types = roomTypeMapper.selectRoomTypeList(query);
        List<HotelAvailabilityVo> list = new ArrayList<>();
        for (HotelRoomType type : types)
        {
            int total = roomMapper.countByTypeId(type.getTypeId());
            if (total <= 0)
            {
                // 没有任何实体房间的房型不参与可售统计
                continue;
            }
            int booked = orderMapper.countBookedRooms(type.getTypeId(), inStr, outStr);
            int available = Math.max(total - booked, 0);

            HotelAvailabilityVo vo = new HotelAvailabilityVo();
            vo.setTypeId(type.getTypeId());
            vo.setTypeName(type.getTypeName());
            vo.setBedType(type.getBedType());
            vo.setArea(type.getArea());
            vo.setMaxOccupancy(type.getMaxOccupancy());
            vo.setBasePrice(type.getBasePrice());
            vo.setAvgScore(type.getAvgScore());
            vo.setFacilities(type.getFacilities());
            vo.setDescription(type.getDescription());
            vo.setCoverImage(type.getCoverImage());
            vo.setTotalRooms(total);
            vo.setBookedRooms(booked);
            vo.setAvailableRooms(available);
            vo.setNights(nights);
            try
            {
                List<HotelPriceCalendar> prices = priceService.dailyPrices(type.getTypeId(), checkInDate, checkOutDate);
                vo.setDailyPrices(prices);
                BigDecimal totalPrice = prices.stream().map(HotelPriceCalendar::getPrice)
                        .reduce(BigDecimal.ZERO, BigDecimal::add);
                vo.setTotalPrice(totalPrice);
                vo.setAvgNightlyPrice(totalPrice.divide(new BigDecimal(nights), 2, RoundingMode.HALF_UP));
            }
            catch (ServiceException e)
            {
                // 单个房型价格未配置不影响整份可售列表，价格留空由前端/助手提示“价格待确认”
                vo.setTotalPrice(null);
                vo.setAvgNightlyPrice(null);
            }
            list.add(vo);
        }
        return list;
    }

    /** 取消订单（待支付/待入住可取消，已支付则标记退款） */
    public int cancel(Long orderId, String reason)
    {
        HotelOrder order = orderMapper.selectOrderById(orderId);
        if (order == null)
        {
            throw new ServiceException("订单不存在");
        }
        if ("2".equals(order.getOrderStatus()) || "3".equals(order.getOrderStatus()))
        {
            throw new ServiceException("已入住/已退房订单不能取消");
        }
        if ("4".equals(order.getOrderStatus()))
        {
            throw new ServiceException("订单已取消");
        }
        HotelOrder update = new HotelOrder();
        update.setOrderId(orderId);
        update.setOrderStatus("4");
        update.setCancelTime(new Date());
        update.setCancelReason(StringUtils.isBlank(reason) ? "用户取消" : reason);
        if ("1".equals(order.getPayStatus()))
        {
            update.setPayStatus("2");
        }
        return orderMapper.updateOrder(update);
    }

    /** 管理员退款 */
    public int refund(Long orderId)
    {
        HotelOrder order = orderMapper.selectOrderById(orderId);
        if (order == null)
        {
            throw new ServiceException("订单不存在");
        }
        if (!"1".equals(order.getPayStatus()))
        {
            throw new ServiceException("订单未支付，无需退款");
        }
        HotelOrder update = new HotelOrder();
        update.setOrderId(orderId);
        update.setPayStatus("2");
        update.setOrderStatus("4");
        update.setCancelTime(new Date());
        update.setCancelReason("管理员退款");
        return orderMapper.updateOrder(update);
    }

    /** 支付成功回调 */
    public int markPaid(Long orderId, String payType, String tradeNo, BigDecimal payAmount)
    {
        int rows = orderMapper.markPaid(orderId, payType, tradeNo, payAmount, new Date());
        if (rows == 0)
        {
            HotelOrder order = orderMapper.selectOrderById(orderId);
            if (order != null && "1".equals(order.getPayStatus()))
            {
                // 幂等：已支付直接返回成功
                return 1;
            }
            throw new ServiceException("订单状态异常，支付失败");
        }
        return rows;
    }

    /** 超时未支付订单自动关闭 */
    public int timeoutCancel()
    {
        Date deadline = new Date(System.currentTimeMillis() - PAY_TIMEOUT_MINUTES * 60L * 1000L);
        List<HotelOrder> list = orderMapper.selectTimeoutOrders(deadline);
        for (HotelOrder order : list)
        {
            HotelOrder update = new HotelOrder();
            update.setOrderId(order.getOrderId());
            update.setOrderStatus("5");
            update.setCancelTime(new Date());
            update.setCancelReason("超时未支付");
            orderMapper.updateOrder(update);
        }
        return list.size();
    }
}
