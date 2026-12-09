package com.ruoyi.system.hotel.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.ruoyi.common.core.exception.ServiceException;
import com.ruoyi.common.core.utils.StringUtils;
import com.ruoyi.system.hotel.domain.HotelCheckin;
import com.ruoyi.system.hotel.domain.HotelGuest;
import com.ruoyi.system.hotel.domain.HotelOrder;
import com.ruoyi.system.hotel.domain.HotelStayChange;
import com.ruoyi.system.hotel.domain.HotelStayRequest;
import com.ruoyi.system.hotel.domain.form.CheckoutForm;
import com.ruoyi.system.hotel.domain.form.StayRequestForm;
import com.ruoyi.system.hotel.mapper.HotelCheckinMapper;
import com.ruoyi.system.hotel.mapper.HotelGuestMapper;
import com.ruoyi.system.hotel.mapper.HotelOrderMapper;
import com.ruoyi.system.hotel.mapper.HotelStayChangeMapper;
import com.ruoyi.system.hotel.mapper.HotelStayRequestMapper;
import com.ruoyi.system.hotel.util.HotelUtils;

/**
 * 住客续住 / 退房申请
 */
@Service
public class HotelStayRequestService
{
    @Autowired
    private HotelStayRequestMapper requestMapper;

    @Autowired
    private HotelCheckinMapper checkinMapper;

    @Autowired
    private HotelGuestMapper guestMapper;

    @Autowired
    private HotelOrderMapper orderMapper;

    @Autowired
    private HotelStayChangeMapper stayChangeMapper;

    @Autowired
    private HotelPriceService priceService;

    @Autowired
    private HotelCheckinService checkinService;

    public List<HotelStayRequest> selectMyRequests(Long userId)
    {
        return requestMapper.selectByUserId(userId);
    }

    public List<HotelStayRequest> selectList(HotelStayRequest query)
    {
        return requestMapper.selectRequestList(query);
    }

    /** 住客申请续住：生成待支付申请，金额按日历价 × 房间数计算 */
    @Transactional(rollbackFor = Exception.class)
    public HotelStayRequest requestExtend(Long userId, StayRequestForm form)
    {
        HotelCheckin checkin = requireOwnedActive(userId, form.getCheckinId());
        if (form.getNewCheckOutDate() == null)
        {
            throw new ServiceException("请选择新的退房日期");
        }
        LocalDate oldOut = HotelUtils.toLocalDate(checkin.getCheckOutTime());
        LocalDate newOut = HotelUtils.toLocalDate(form.getNewCheckOutDate());
        if (oldOut == null || newOut == null || !newOut.isAfter(oldOut))
        {
            throw new ServiceException("新的退房日期必须晚于当前预计退房日期");
        }
        int nights = (int) ChronoUnit.DAYS.between(oldOut, newOut);

        HotelOrder order = checkin.getOrderId() == null ? null : orderMapper.selectOrderById(checkin.getOrderId());
        int roomCount = order != null && order.getRoomCount() != null && order.getRoomCount() > 0
                ? order.getRoomCount() : 1;
        BigDecimal perRoom = priceService.sumPrice(checkin.getTypeId(), checkin.getCheckOutTime(),
                HotelUtils.toSqlDate(newOut));
        BigDecimal amount = perRoom.multiply(new BigDecimal(roomCount)).setScale(2, RoundingMode.HALF_UP);

        HotelStayRequest request = new HotelStayRequest();
        request.setCheckinId(checkin.getCheckinId());
        request.setOrderId(checkin.getOrderId());
        request.setUserId(userId);
        request.setRequestType("1");
        request.setOldCheckOut(checkin.getCheckOutTime());
        request.setNewCheckOut(HotelUtils.toSqlDate(newOut));
        request.setNights(nights);
        request.setAmount(amount);
        request.setPayStatus("0");
        request.setPayNo(HotelUtils.payNo());
        request.setPayType("");
        request.setStatus("0");
        request.setReason(form.getReason());
        request.setHandleRemark("");
        requestMapper.insertRequest(request);
        return requestMapper.selectRequestById(request.getRequestId());
    }

    /** 住客申请退房：记录申请并立即完成退房，返回入住记录供前端进入评分 */
    @Transactional(rollbackFor = Exception.class)
    public HotelCheckin requestCheckout(Long userId, StayRequestForm form)
    {
        HotelCheckin checkin = requireOwnedActive(userId, form.getCheckinId());

        HotelStayRequest request = new HotelStayRequest();
        request.setCheckinId(checkin.getCheckinId());
        request.setOrderId(checkin.getOrderId());
        request.setUserId(userId);
        request.setRequestType("2");
        request.setOldCheckOut(checkin.getCheckOutTime());
        request.setNights(0);
        request.setAmount(BigDecimal.ZERO);
        request.setPayStatus("0");
        request.setPayNo(HotelUtils.payNo());
        request.setPayType("");
        request.setStatus("1");
        request.setReason(form.getReason());
        request.setHandleRemark("住客自助退房，系统已自动完成");
        requestMapper.insertRequest(request);

        CheckoutForm checkout = new CheckoutForm();
        checkout.setCheckinId(checkin.getCheckinId());
        checkout.setOtherAmount(BigDecimal.ZERO);
        checkout.setRemark("住客自助退房");
        return checkinService.checkout(checkout);
    }

    /** 续住费用支付信息（系统内模拟支付） */
    public Map<String, Object> payInfo(Long requestId, Long userId)
    {
        HotelStayRequest request = requireOwned(requestId, userId);
        if (!"1".equals(request.getRequestType()))
        {
            throw new ServiceException("该申请无需支付");
        }
        if ("1".equals(request.getPayStatus()))
        {
            throw new ServiceException("该申请已支付");
        }
        if (!"0".equals(request.getStatus()))
        {
            throw new ServiceException("申请状态不可支付");
        }
        Map<String, Object> data = new HashMap<>();
        data.put("requestId", request.getRequestId());
        data.put("payNo", request.getPayNo());
        data.put("amount", request.getAmount());
        data.put("nights", request.getNights());
        data.put("mode", "mock");
        return data;
    }

    /** 模拟支付成功：标记已支付并自动完成续住 */
    @Transactional(rollbackFor = Exception.class)
    public HotelStayRequest mockPaid(String payNo, Long userId)
    {
        HotelStayRequest request = requestMapper.selectRequestByPayNo(payNo);
        if (request == null)
        {
            throw new ServiceException("支付单不存在");
        }
        if (userId != null && !userId.equals(request.getUserId()))
        {
            throw new ServiceException("无权操作该申请");
        }
        if ("1".equals(request.getPayStatus()))
        {
            return requestMapper.selectRequestById(request.getRequestId());
        }
        if (!"1".equals(request.getRequestType()))
        {
            throw new ServiceException("该申请无需支付");
        }
        if (!"0".equals(request.getStatus()))
        {
            throw new ServiceException("申请状态不可支付");
        }

        HotelStayRequest update = new HotelStayRequest();
        update.setRequestId(request.getRequestId());
        update.setPayStatus("1");
        update.setPayType("mock");
        update.setPayTime(new Date());
        update.setStatus("1");
        update.setHandleRemark("住客在线支付续住房费，系统自动续住");
        requestMapper.updateRequest(update);

        applyExtend(request);
        return requestMapper.selectRequestById(request.getRequestId());
    }

    private void applyExtend(HotelStayRequest request)
    {
        HotelCheckin checkin = checkinMapper.selectCheckinById(request.getCheckinId());
        if (checkin == null)
        {
            throw new ServiceException("入住记录不存在");
        }
        if (!"0".equals(checkin.getStatus()))
        {
            throw new ServiceException("该住客已退房，无法续住");
        }
        BigDecimal amount = request.getAmount() == null ? BigDecimal.ZERO : request.getAmount();

        HotelCheckin checkinUpdate = new HotelCheckin();
        checkinUpdate.setCheckinId(checkin.getCheckinId());
        checkinUpdate.setCheckOutTime(request.getNewCheckOut());
        BigDecimal total = (checkin.getTotalAmount() == null ? BigDecimal.ZERO : checkin.getTotalAmount()).add(amount);
        checkinUpdate.setTotalAmount(total);
        checkinUpdate.setUpdateBy("guest:" + request.getUserId());
        checkinMapper.updateCheckin(checkinUpdate);

        if (checkin.getOrderId() != null)
        {
            HotelOrder order = orderMapper.selectOrderById(checkin.getOrderId());
            if (order != null)
            {
                HotelOrder orderUpdate = new HotelOrder();
                orderUpdate.setOrderId(order.getOrderId());
                orderUpdate.setCheckOutDate(request.getNewCheckOut());
                LocalDate in = HotelUtils.toLocalDate(order.getCheckInDate());
                LocalDate out = HotelUtils.toLocalDate(request.getNewCheckOut());
                if (in != null && out != null)
                {
                    orderUpdate.setNights((int) ChronoUnit.DAYS.between(in, out));
                }
                orderUpdate.setTotalAmount((order.getTotalAmount() == null ? BigDecimal.ZERO : order.getTotalAmount()).add(amount));
                orderUpdate.setPayAmount((order.getPayAmount() == null ? BigDecimal.ZERO : order.getPayAmount()).add(amount));
                orderMapper.updateOrder(orderUpdate);
            }
        }

        HotelStayChange change = new HotelStayChange();
        change.setCheckinId(checkin.getCheckinId());
        change.setChangeType("2");
        change.setOldCheckOut(checkin.getCheckOutTime());
        change.setNewCheckOut(request.getNewCheckOut());
        change.setAmount(amount);
        change.setReason(StringUtils.isBlank(request.getReason()) ? "住客自助续住" : request.getReason());
        change.setOperator("guest:" + request.getUserId());
        stayChangeMapper.insertStayChange(change);
    }

    private HotelStayRequest requireOwned(Long requestId, Long userId)
    {
        HotelStayRequest request = requestMapper.selectRequestById(requestId);
        if (request == null)
        {
            throw new ServiceException("申请不存在");
        }
        if (userId != null && !userId.equals(request.getUserId()))
        {
            throw new ServiceException("无权操作该申请");
        }
        return request;
    }

    private HotelCheckin requireOwnedActive(Long userId, Long checkinId)
    {
        if (checkinId == null)
        {
            throw new ServiceException("入住记录不能为空");
        }
        HotelCheckin checkin = checkinMapper.selectCheckinById(checkinId);
        if (checkin == null)
        {
            throw new ServiceException("入住记录不存在");
        }
        HotelGuest guest = checkin.getGuestId() == null ? null : guestMapper.selectGuestById(checkin.getGuestId());
        if (guest == null || userId == null || !userId.equals(guest.getUserId()))
        {
            throw new ServiceException("无权操作该入住记录");
        }
        if (!"0".equals(checkin.getStatus()))
        {
            throw new ServiceException("该次入住已退房");
        }
        return checkin;
    }
}
