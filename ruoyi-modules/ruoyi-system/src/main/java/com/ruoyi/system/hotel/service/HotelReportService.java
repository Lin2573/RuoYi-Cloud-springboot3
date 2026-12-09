package com.ruoyi.system.hotel.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import com.ruoyi.system.hotel.domain.HotelCheckin;
import com.ruoyi.system.hotel.domain.vo.OccupancyReportVo;
import com.ruoyi.system.hotel.domain.vo.RevenueReportVo;
import com.ruoyi.system.hotel.mapper.HotelCheckinMapper;
import com.ruoyi.system.hotel.mapper.HotelOrderMapper;
import com.ruoyi.system.hotel.mapper.HotelRoomMapper;
import com.ruoyi.system.hotel.util.HotelUtils;

/**
 * 报表统计：营收 / 入住率
 */
@Service
public class HotelReportService
{
    @Autowired
    private HotelOrderMapper orderMapper;

    @Autowired
    private HotelCheckinMapper checkinMapper;

    @Autowired
    private HotelRoomMapper roomMapper;

    /** 按天营收 */
    public List<RevenueReportVo> revenue(Date begin, Date end)
    {
        String beginStr = HotelUtils.format(begin);
        String endStr = HotelUtils.format(end);
        List<Map<String, Object>> rows = orderMapper.selectRevenueReport(beginStr, endStr);
        List<RevenueReportVo> list = new ArrayList<>();
        for (Map<String, Object> row : rows)
        {
            RevenueReportVo vo = new RevenueReportVo();
            vo.setStatDate(String.valueOf(row.get("statDate")));
            vo.setOrderCount(toInt(row.get("orderCount")));
            vo.setRoomNights(toInt(row.get("roomNights")));
            vo.setAmount(toDecimal(row.get("amount")));
            list.add(vo);
        }
        return list;
    }

    /** 按天入住率 */
    public List<OccupancyReportVo> occupancy(Date begin, Date end)
    {
        LocalDate start = HotelUtils.toLocalDate(begin);
        LocalDate stop = HotelUtils.toLocalDate(end);
        int totalRooms = roomMapper.countAll();
        List<OccupancyReportVo> list = new ArrayList<>();
        if (start == null || stop == null || totalRooms == 0)
        {
            return list;
        }
        List<HotelCheckin> checkins = checkinMapper.selectCheckinBetween(
                HotelUtils.toSqlDate(start), HotelUtils.toSqlDate(stop.plusDays(1)));
        for (LocalDate date = start; !date.isAfter(stop); date = date.plusDays(1))
        {
            java.util.Set<Long> rooms = new java.util.HashSet<>();
            Date dayStart = HotelUtils.toSqlDate(date);
            Date dayEnd = HotelUtils.toSqlDate(date.plusDays(1));
            for (HotelCheckin checkin : checkins)
            {
                Date in = checkin.getCheckInTime();
                Date out = checkin.getActualOutTime();
                if (in != null && in.before(dayEnd) && (out == null || out.after(dayStart)))
                {
                    if (checkin.getRoomId() != null) rooms.add(checkin.getRoomId());
                }
            }
            int occupied = rooms.size();
            OccupancyReportVo vo = new OccupancyReportVo();
            vo.setStatDate(date.format(HotelUtils.DATE_FMT));
            vo.setTotalRooms(totalRooms);
            vo.setOccupiedRooms(occupied);
            vo.setRate(new BigDecimal(occupied * 100).divide(new BigDecimal(totalRooms), 2, RoundingMode.HALF_UP));
            list.add(vo);
        }
        return list;
    }

    public List<Map<String, Object>> dashboard(Date begin, Date end)
    {
        return orderMapper.selectDashboard(HotelUtils.format(begin), HotelUtils.format(end));
    }

    /** 首页概览 */
    public Map<String, Object> summary()
    {
        Map<String, Object> data = new HashMap<>();
        LocalDate today = LocalDate.now();
        List<RevenueReportVo> todayRevenue = revenue(HotelUtils.toSqlDate(today), HotelUtils.toSqlDate(today));
        BigDecimal amount = todayRevenue.isEmpty() ? BigDecimal.ZERO : todayRevenue.get(0).getAmount();
        int totalRooms = roomMapper.countAll();

        Map<String, Object> counts = orderMapper.selectCurrentCounts();
        int inHouse = toInt(counts.get("inHouse"));
        int pendingCheckin = toInt(counts.get("pendingCheckin"));

        data.put("todayRevenue", amount);
        data.put("inHouse", inHouse);
        data.put("totalRooms", totalRooms);
        data.put("pendingCheckin", pendingCheckin);
        data.put("occupancyRate", totalRooms == 0 ? BigDecimal.ZERO
                : new BigDecimal(inHouse * 100).divide(new BigDecimal(totalRooms), 2, RoundingMode.HALF_UP));
        return data;
    }

    private Integer toInt(Object value)
    {
        return value == null ? 0 : Integer.valueOf(String.valueOf(value));
    }

    private BigDecimal toDecimal(Object value)
    {
        return value == null ? BigDecimal.ZERO : new BigDecimal(String.valueOf(value));
    }
}
