package com.ruoyi.system.hotel.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.Date;
import java.util.List;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.ruoyi.common.core.exception.ServiceException;
import com.ruoyi.common.core.utils.StringUtils;
import com.ruoyi.common.security.utils.SecurityUtils;
import com.ruoyi.system.hotel.domain.HotelCheckin;
import com.ruoyi.system.hotel.domain.HotelGuest;
import com.ruoyi.system.hotel.domain.HotelOrder;
import com.ruoyi.system.hotel.domain.HotelRoom;
import com.ruoyi.system.hotel.domain.HotelRoomType;
import com.ruoyi.system.hotel.domain.HotelStayChange;
import com.ruoyi.system.hotel.domain.form.CheckinForm;
import com.ruoyi.system.hotel.domain.form.CheckoutForm;
import com.ruoyi.system.hotel.domain.form.ExtendForm;
import com.ruoyi.system.hotel.domain.form.RoomChangeForm;
import com.ruoyi.system.hotel.domain.vo.CheckinPrecheckVo;
import com.ruoyi.system.hotel.mapper.HotelCheckinMapper;
import com.ruoyi.system.hotel.mapper.HotelGuestMapper;
import com.ruoyi.system.hotel.mapper.HotelOrderMapper;
import com.ruoyi.system.hotel.mapper.HotelRoomMapper;
import com.ruoyi.system.hotel.mapper.HotelRoomTypeMapper;
import com.ruoyi.system.hotel.mapper.HotelStayChangeMapper;
import com.ruoyi.system.hotel.util.HotelUtils;

/**
 * 前台：入住登记 / 换房 / 续住 / 退房结账
 */
@Service
public class HotelCheckinService
{
    @Autowired
    private HotelCheckinMapper checkinMapper;

    @Autowired
    private HotelOrderMapper orderMapper;

    @Autowired
    private HotelRoomMapper roomMapper;

    @Autowired
    private HotelGuestMapper guestMapper;

    @Autowired
    private HotelRoomTypeMapper roomTypeMapper;

    @Autowired
    private HotelStayChangeMapper stayChangeMapper;

    @Autowired
    private HotelPriceService priceService;

    public List<HotelCheckin> selectList(HotelCheckin query)
    {
        return checkinMapper.selectCheckinList(query);
    }

    public HotelCheckin selectById(Long checkinId)
    {
        return checkinMapper.selectCheckinById(checkinId);
    }

    public List<HotelCheckin> selectByUserId(Long userId)
    {
        return checkinMapper.selectByUserId(userId);
    }

    public List<HotelStayChange> selectChanges(Long checkinId)
    {
        return stayChangeMapper.selectByCheckinId(checkinId);
    }

    /** 入住登记 */
    @Transactional(rollbackFor = Exception.class)
    public HotelCheckin checkIn(CheckinForm form)
    {
        if (form.getOrderId() == null || form.getRoomId() == null)
        {
            throw new ServiceException("订单和房间不能为空");
        }
        HotelOrder order = orderMapper.selectOrderById(form.getOrderId());
        if (order == null)
        {
            throw new ServiceException("订单不存在");
        }
        if (!"1".equals(order.getPayStatus()))
        {
            throw new ServiceException("订单未支付，不能办理入住");
        }
        if (!"1".equals(order.getOrderStatus()))
        {
            throw new ServiceException("订单状态不是待入住，不能办理入住");
        }
        HotelRoom room = roomMapper.selectRoomById(form.getRoomId());
        if (room == null)
        {
            throw new ServiceException("房间不存在");
        }
        if (!"0".equals(room.getStatus()))
        {
            throw new ServiceException("房间" + room.getRoomNo() + "当前不可用");
        }
        if (!room.getTypeId().equals(order.getTypeId()))
        {
            throw new ServiceException("房间房型与订单房型不一致");
        }

        // 住客档案：优先复用用户档案
        // 姓名与电话是住客必备信息，缺失时回退到订单联系人
        String realName = StringUtils.isBlank(form.getRealName()) ? order.getContactName() : form.getRealName();
        String phone = StringUtils.isBlank(form.getPhone()) ? order.getContactPhone() : form.getPhone();
        if (StringUtils.isBlank(realName))
        {
            throw new ServiceException("住客姓名不能为空");
        }
        if (StringUtils.isBlank(phone))
        {
            throw new ServiceException("联系电话不能为空");
        }
        HotelGuest guest = guestMapper.selectGuestByUserId(order.getUserId());
        if (guest == null)
        {
            guest = new HotelGuest();
            guest.setUserId(order.getUserId());
            guest.setRealName(realName);
            guest.setPhone(phone);
            guest.setGender(form.getGender());
            guest.setCreateBy(SecurityUtils.getUsername());
            guestMapper.insertGuest(guest);
        }
        else
        {
            HotelGuest update = new HotelGuest();
            update.setGuestId(guest.getGuestId());
            update.setRealName(realName);
            update.setPhone(phone);
            guestMapper.updateGuest(update);
        }

        HotelCheckin checkin = new HotelCheckin();
        checkin.setOrderId(order.getOrderId());
        checkin.setGuestId(guest.getGuestId());
        checkin.setTypeId(order.getTypeId());
        checkin.setRoomId(room.getRoomId());
        checkin.setRoomNo(room.getRoomNo());
        checkin.setCheckInTime(new Date());
        checkin.setCheckOutTime(order.getCheckOutDate());
        checkin.setDeposit(form.getDeposit() == null ? BigDecimal.ZERO : form.getDeposit());
        checkin.setTotalAmount(order.getPayAmount());
        checkin.setStatus("0");
        checkin.setFaceVerified(StringUtils.isBlank(form.getFaceVerified()) ? "0" : form.getFaceVerified());
        checkin.setOperator(SecurityUtils.getUsername());
        checkin.setRemark(form.getRemark());
        checkinMapper.insertCheckin(checkin);

        // 房态：在住
        if (roomMapper.changeRoomStatus(room.getRoomId(), "0", "2") == 0)
        {
            throw new ServiceException("房间已不可用，请重新选房");
        }

        // 订单：已入住 + 分配房间
        HotelOrder orderUpdate = new HotelOrder();
        orderUpdate.setOrderId(order.getOrderId());
        orderUpdate.setRoomId(room.getRoomId());
        orderUpdate.setOrderStatus("2");
        orderMapper.updateOrder(orderUpdate);

        return checkinMapper.selectCheckinById(checkin.getCheckinId());
    }

    /** 换房 */
    @Transactional(rollbackFor = Exception.class)
    public HotelCheckin changeRoom(RoomChangeForm form)
    {
        HotelCheckin checkin = requireActive(form.getCheckinId());
        if (form.getNewRoomId() == null)
        {
            throw new ServiceException("新房间不能为空");
        }
        if (form.getNewRoomId().equals(checkin.getRoomId()))
        {
            throw new ServiceException("新房间与原房间相同");
        }
        HotelRoom newRoom = roomMapper.selectRoomById(form.getNewRoomId());
        if (newRoom == null)
        {
            throw new ServiceException("新房间不存在");
        }
        if (!"0".equals(newRoom.getStatus()))
        {
            throw new ServiceException("房间" + newRoom.getRoomNo() + "当前不可用");
        }

        // 换房差价：按剩余晚数 × 两个房型基准价差额
        BigDecimal amount = BigDecimal.ZERO;
        HotelRoomType oldType = roomTypeMapper.selectRoomTypeById(checkin.getTypeId());
        HotelRoomType newType = roomTypeMapper.selectRoomTypeById(newRoom.getTypeId());
        if (oldType != null && newType != null && oldType.getBasePrice() != null && newType.getBasePrice() != null)
        {
            LocalDate today = LocalDate.now();
            LocalDate out = HotelUtils.toLocalDate(checkin.getCheckOutTime());
            long leftNights = out == null ? 0 : java.time.temporal.ChronoUnit.DAYS.between(today, out);
            if (leftNights > 0)
            {
                amount = newType.getBasePrice().subtract(oldType.getBasePrice())
                        .multiply(new BigDecimal(leftNights)).setScale(2, RoundingMode.HALF_UP);
            }
        }

        // 原房间转为待清扫，新房间在住
        roomMapper.updateRoomStatus(checkin.getRoomId(), "4");
        if (roomMapper.changeRoomStatus(newRoom.getRoomId(), "0", "2") == 0)
        {
            throw new ServiceException("房间已不可用，请重新选房");
        }

        HotelCheckin update = new HotelCheckin();
        update.setCheckinId(checkin.getCheckinId());
        update.setRoomId(newRoom.getRoomId());
        update.setRoomNo(newRoom.getRoomNo());
        update.setUpdateBy(SecurityUtils.getUsername());
        checkinMapper.updateCheckin(update);

        HotelStayChange change = new HotelStayChange();
        change.setCheckinId(checkin.getCheckinId());
        change.setChangeType("1");
        change.setOldRoomId(checkin.getRoomId());
        change.setNewRoomId(newRoom.getRoomId());
        change.setAmount(amount.compareTo(BigDecimal.ZERO) < 0 ? BigDecimal.ZERO : amount);
        change.setReason(form.getReason());
        change.setOperator(SecurityUtils.getUsername());
        stayChangeMapper.insertStayChange(change);

        if (checkin.getOrderId() != null)
        {
            HotelOrder orderUpdate = new HotelOrder();
            orderUpdate.setOrderId(checkin.getOrderId());
            orderUpdate.setRoomId(newRoom.getRoomId());
            orderMapper.updateOrder(orderUpdate);
        }
        return checkinMapper.selectCheckinById(checkin.getCheckinId());
    }

    /** 续住 */
    @Transactional(rollbackFor = Exception.class)
    public HotelCheckin extend(ExtendForm form)
    {
        HotelCheckin checkin = requireActive(form.getCheckinId());
        if (form.getNewCheckOutDate() == null)
        {
            throw new ServiceException("新的离店日期不能为空");
        }
        LocalDate oldOut = HotelUtils.toLocalDate(checkin.getCheckOutTime());
        LocalDate newOut = HotelUtils.toLocalDate(form.getNewCheckOutDate());
        if (oldOut == null || !newOut.isAfter(oldOut))
        {
            throw new ServiceException("续住后的离店日期必须晚于原离店日期");
        }
        BigDecimal extra = priceService.sumPrice(checkin.getTypeId(), checkin.getCheckOutTime(),
                HotelUtils.toSqlDate(newOut));

        HotelCheckin update = new HotelCheckin();
        update.setCheckinId(checkin.getCheckinId());
        update.setCheckOutTime(HotelUtils.toSqlDate(newOut));
        BigDecimal total = checkin.getTotalAmount() == null ? extra : checkin.getTotalAmount().add(extra);
        update.setTotalAmount(total);
        update.setUpdateBy(SecurityUtils.getUsername());
        checkinMapper.updateCheckin(update);

        HotelStayChange change = new HotelStayChange();
        change.setCheckinId(checkin.getCheckinId());
        change.setChangeType("2");
        change.setOldCheckOut(checkin.getCheckOutTime());
        change.setNewCheckOut(HotelUtils.toSqlDate(newOut));
        change.setAmount(extra);
        change.setReason(form.getReason());
        change.setOperator(SecurityUtils.getUsername());
        stayChangeMapper.insertStayChange(change);

        if (checkin.getOrderId() != null)
        {
            HotelOrder order = orderMapper.selectOrderById(checkin.getOrderId());
            if (order != null)
            {
                HotelOrder orderUpdate = new HotelOrder();
                orderUpdate.setOrderId(order.getOrderId());
                orderUpdate.setCheckOutDate(HotelUtils.toSqlDate(newOut));
                orderUpdate.setNights((int) java.time.temporal.ChronoUnit.DAYS.between(
                        HotelUtils.toLocalDate(order.getCheckInDate()), newOut));
                orderUpdate.setTotalAmount(order.getTotalAmount().add(extra));
                orderUpdate.setPayAmount(order.getPayAmount().add(extra));
                orderMapper.updateOrder(orderUpdate);
            }
        }
        return checkinMapper.selectCheckinById(checkin.getCheckinId());
    }

    /** 退房结账 */
    @Transactional(rollbackFor = Exception.class)
    public HotelCheckin checkout(CheckoutForm form)
    {
        HotelCheckin checkin = requireActive(form.getCheckinId());

        BigDecimal other = form.getOtherAmount() == null ? BigDecimal.ZERO : form.getOtherAmount();
        BigDecimal total = checkin.getTotalAmount() == null ? other : checkin.getTotalAmount().add(other);

        HotelCheckin update = new HotelCheckin();
        update.setCheckinId(checkin.getCheckinId());
        update.setStatus("1");
        update.setActualOutTime(new Date());
        update.setTotalAmount(total);
        update.setUpdateBy(SecurityUtils.getUsername());
        if (StringUtils.isNotBlank(form.getRemark()))
        {
            update.setRemark(form.getRemark());
        }
        checkinMapper.updateCheckin(update);

        // 房间转待清扫
        roomMapper.updateRoomStatus(checkin.getRoomId(), "4");

        if (checkin.getOrderId() != null)
        {
            HotelOrder orderUpdate = new HotelOrder();
            orderUpdate.setOrderId(checkin.getOrderId());
            orderUpdate.setOrderStatus("3");
            orderMapper.updateOrder(orderUpdate);
        }
        return checkinMapper.selectCheckinById(checkin.getCheckinId());
    }

    /**
     * 入住预检：只读校验订单能否办理入住，并返回该房型当前可分配的空闲房间。
     *
     * <p>不抛异常、不写库。校验口径与 {@link #checkIn} 完全一致，
     * 前台助手可以先用它回答“这单能不能办、为什么不能办”。</p>
     */
    public CheckinPrecheckVo precheck(Long orderId)
    {
        CheckinPrecheckVo vo = new CheckinPrecheckVo();
        vo.setCanCheckIn(false);
        if (orderId == null)
        {
            vo.setReason("订单号不能为空");
            return vo;
        }
        HotelOrder order = orderMapper.selectOrderById(orderId);
        if (order == null)
        {
            vo.setReason("订单不存在");
            return vo;
        }
        vo.setOrderId(order.getOrderId());
        vo.setOrderNo(order.getOrderNo());
        vo.setContactName(order.getContactName());
        vo.setContactPhone(order.getContactPhone());
        vo.setTypeId(order.getTypeId());
        vo.setTypeName(order.getTypeName());
        vo.setCheckInDate(order.getCheckInDate());
        vo.setCheckOutDate(order.getCheckOutDate());
        vo.setRoomCount(order.getRoomCount());
        vo.setPayStatus(order.getPayStatus());
        vo.setOrderStatus(order.getOrderStatus());

        List<HotelRoom> rooms = roomMapper.selectAvailableRooms(order.getTypeId());
        vo.setAvailableRooms(rooms);
        vo.setAvailableRoomCount(rooms.size());

        if (!"1".equals(order.getPayStatus()))
        {
            vo.setReason("订单未支付（当前支付状态：" + payStatusText(order.getPayStatus()) + "），不能办理入住");
            return vo;
        }
        if (!"1".equals(order.getOrderStatus()))
        {
            vo.setReason("订单状态为「" + orderStatusText(order.getOrderStatus())
                    + "」，只有「待入住」订单才能办理入住");
            return vo;
        }
        if (rooms.isEmpty())
        {
            vo.setReason("该房型当前没有空闲房间，请先完成清扫/维修或安排换房");
            return vo;
        }
        int need = order.getRoomCount() == null ? 1 : order.getRoomCount();
        if (rooms.size() < need)
        {
            vo.setReason("该房型当前仅剩 " + rooms.size() + " 间空闲，少于订单所需的 " + need + " 间");
            return vo;
        }
        vo.setCanCheckIn(true);
        return vo;
    }

    /** 订单状态文案 */
    private String orderStatusText(String status)
    {
        if (status == null) return "未知";
        switch (status)
        {
            case "0": return "待支付";
            case "1": return "待入住";
            case "2": return "已入住";
            case "3": return "已退房";
            case "4": return "已取消";
            case "5": return "已超时";
            default: return "未知(" + status + ")";
        }
    }

    /** 支付状态文案 */
    private String payStatusText(String status)
    {
        if (status == null) return "未知";
        switch (status)
        {
            case "0": return "待支付";
            case "1": return "已支付";
            case "2": return "已退款";
            default: return "未知(" + status + ")";
        }
    }

    private HotelCheckin requireActive(Long checkinId)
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
        if (!"0".equals(checkin.getStatus()))
        {
            throw new ServiceException("该住客已退房");
        }
        return checkin;
    }
}
