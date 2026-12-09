package com.ruoyi.system.hotel.assistant.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.alibaba.fastjson2.JSONObject;
import com.ruoyi.system.hotel.assistant.domain.AssistantSession;
import com.ruoyi.system.hotel.domain.HotelFaq;
import com.ruoyi.system.hotel.domain.HotelOrder;
import com.ruoyi.system.hotel.domain.HotelPricePolicy;
import com.ruoyi.system.hotel.domain.HotelRoom;
import com.ruoyi.system.hotel.domain.HotelRoomType;
import com.ruoyi.system.hotel.domain.vo.HotelAvailabilityVo;
import com.ruoyi.system.hotel.domain.vo.OccupancyReportVo;
import com.ruoyi.system.hotel.domain.vo.RevenueReportVo;
import com.ruoyi.system.hotel.service.HotelFaqService;
import com.ruoyi.system.hotel.service.HotelOrderService;
import com.ruoyi.system.hotel.service.HotelPriceService;
import com.ruoyi.system.hotel.service.HotelReportService;
import com.ruoyi.system.hotel.service.HotelRoomService;
import com.ruoyi.system.hotel.service.HotelRoomTypeService;
import com.ruoyi.system.hotel.util.HotelUtils;

/**
 * 智能助手的工具执行器
 *
 * <p>省钱要点：所有返回值都是压扁的短文本行，不是完整 JSON。模型读 100 字和读 3000 字
 * 的 input token 差 30 倍，而结论只取决于其中几个数字。</p>
 *
 * <p>同时做角色白名单校验：即使模型被诱导调用越权工具，这里也会拒绝。</p>
 */
@Service
public class HotelAssistantToolService
{
    private static final Logger log = LoggerFactory.getLogger(HotelAssistantToolService.class);

    private static final Set<String> GUEST_TOOLS = new HashSet<>(
            Arrays.asList("query_room_availability", "query_my_orders", "search_hotel_policy"));

    private static final Set<String> RECEPTION_TOOLS = new HashSet<>(
            Arrays.asList("query_room_status_board", "query_pending_checkin_orders", "query_room_availability"));

    private static final Set<String> ADMIN_TOOLS = new HashSet<>(
            Arrays.asList("query_business_overview", "query_price_setting", "query_room_availability"));

    /** 明细最多返回几条，防止一次塞爆上下文 */
    private static final int MAX_ROWS = 6;

    @Autowired
    private HotelOrderService orderService;

    @Autowired
    private HotelRoomService roomService;

    @Autowired
    private HotelReportService reportService;

    @Autowired
    private HotelPriceService priceService;

    @Autowired
    private HotelRoomTypeService roomTypeService;

    @Autowired
    private HotelFaqService faqService;

    /**
     * 执行一次工具调用
     *
     * @param role     guest / reception / admin
     * @param name     工具名
     * @param args     模型给出的参数
     * @param userId   当前登录用户，住客订单只按本人过滤
     * @param session  会话，用于回填槽位
     */
    public String execute(String role, String name, JSONObject args, Long userId, AssistantSession session)
    {
        if (!allowed(role, name))
        {
            return "当前身份无权使用该查询。";
        }
        JSONObject a = args == null ? new JSONObject() : args;
        try
        {
            switch (name)
            {
                case "query_room_availability":
                    return availability(a, session);
                case "query_my_orders":
                    return myOrders(userId, a);
                case "search_hotel_policy":
                    return policy(a);
                case "query_room_status_board":
                    return statusBoard();
                case "query_pending_checkin_orders":
                    return pendingOrders(a);
                case "query_business_overview":
                    return businessOverview(a);
                case "query_price_setting":
                    return priceSetting();
                default:
                    return "暂不支持该查询。";
            }
        }
        catch (Exception e)
        {
            log.warn("酒店助手工具执行失败 role={} tool={} msg={}", role, name, e.getMessage());
            return "查询失败：" + safeMsg(e.getMessage());
        }
    }

    private boolean allowed(String role, String name)
    {
        if ("reception".equals(role))
        {
            return RECEPTION_TOOLS.contains(name);
        }
        if ("admin".equals(role))
        {
            return ADMIN_TOOLS.contains(name);
        }
        return GUEST_TOOLS.contains(name);
    }

    // ------------------------------------------------------------------ 房态

    private String availability(JSONObject args, AssistantSession session)
    {
        LocalDate in = parseDate(str(args, "checkInDate"));
        LocalDate out = parseDate(str(args, "checkOutDate"));
        if (in == null || out == null)
        {
            return "缺少可识别的入住/离店日期，请先用 yyyy-MM-dd 格式向用户确认。";
        }
        if (!out.isAfter(in))
        {
            return "离店日期必须晚于入住日期。";
        }
        if (in.isBefore(LocalDate.now()))
        {
            return "入住日期早于今天（" + LocalDate.now().format(HotelUtils.DATE_FMT) + "），无法查询历史房态。";
        }

        List<HotelAvailabilityVo> list = orderService.availability(HotelUtils.toSqlDate(in), HotelUtils.toSqlDate(out));
        // 命中即回填槽位，后续“再加一晚”不用模型重新解析
        session.setCheckInDate(in.format(HotelUtils.DATE_FMT));
        session.setCheckOutDate(out.format(HotelUtils.DATE_FMT));

        StringBuilder sb = new StringBuilder();
        sb.append(in.format(HotelUtils.DATE_FMT)).append("~").append(out.format(HotelUtils.DATE_FMT))
                .append("（").append(HotelUtils.nights(HotelUtils.toSqlDate(in), HotelUtils.toSqlDate(out))).append("晚）");
        if (list == null || list.isEmpty())
        {
            sb.append("：暂无可售房型。");
            return sb.toString();
        }
        int shown = 0;
        StringBuilder body = new StringBuilder();
        for (HotelAvailabilityVo vo : list)
        {
            if (shown++ >= MAX_ROWS)
            {
                break;
            }
            body.append(vo.getTypeName())
                    .append(" 剩").append(nvl(vo.getAvailableRooms())).append("间")
                    .append(" 均").append(money(vo.getAvgNightlyPrice())).append("元/晚")
                    .append(" 可住").append(nvl(vo.getMaxOccupancy())).append("人；");
        }
        sb.append("：").append(body);
        return trimTail(sb.toString());
    }

    // ------------------------------------------------------------------ 住客订单

    private String myOrders(Long userId, JSONObject args)
    {
        List<HotelOrder> all = orderService.selectMyOrders(userId);
        if (all == null || all.isEmpty())
        {
            return "该用户名下没有订单。";
        }
        String filter = str(args, "orderStatus");
        List<HotelOrder> list = new ArrayList<>();
        for (HotelOrder o : all)
        {
            if (filter == null || filter.equals(o.getOrderStatus()))
            {
                list.add(o);
            }
        }
        if (list.isEmpty())
        {
            return "没有符合该状态的订单。";
        }
        StringBuilder sb = new StringBuilder("共" + list.size() + "单：");
        int shown = 0;
        for (HotelOrder o : list)
        {
            if (shown++ >= MAX_ROWS)
            {
                break;
            }
            sb.append(o.getOrderNo())
                    .append("|").append(orderStatusText(o.getOrderStatus()))
                    .append("|").append(md(o.getCheckInDate())).append("~").append(md(o.getCheckOutDate()))
                    .append("|").append(o.getTypeName())
                    .append("|").append(money(o.getPayAmount() != null ? o.getPayAmount() : o.getTotalAmount())).append("元；");
        }
        return trimTail(sb.toString());
    }

    // ------------------------------------------------------------------ 政策

    private String policy(JSONObject args)
    {
        String kw = str(args, "keyword");
        if (kw == null)
        {
            kw = "政策";
        }
        List<HotelFaq> list = faqService.search(kw);
        if (list == null || list.isEmpty())
        {
            return "未检索到「" + kw + "」相关的政策条目。";
        }
        StringBuilder sb = new StringBuilder();
        int shown = 0;
        for (HotelFaq f : list)
        {
            if (shown++ >= 3)
            {
                break;
            }
            sb.append(f.getQuestion()).append("：").append(shorten(f.getAnswer(), 120)).append("\n");
        }
        return sb.toString().trim();
    }

    // ------------------------------------------------------------------ 前台

    private String statusBoard()
    {
        List<HotelRoom> list = roomService.statusBoard();
        if (list == null || list.isEmpty())
        {
            return "暂无房间数据。";
        }
        int[] c = new int[5];
        StringBuilder free = new StringBuilder();
        for (HotelRoom r : list)
        {
            int s = toInt(r.getStatus(), -1);
            if (s >= 0 && s < 5)
            {
                c[s]++;
                if (s == 0)
                {
                    free.append(r.getRoomNo()).append(" ");
                }
            }
        }
        return "共" + list.size() + "间：空闲" + c[0] + "间（" + free.toString().trim() + "）；在住" + c[2]
                + "间；待清扫" + c[4] + "间；维修" + c[3] + "间；已预订" + c[1] + "间";
    }

    private String pendingOrders(JSONObject args)
    {
        HotelOrder query = new HotelOrder();
        query.setOrderStatus("1");
        List<HotelOrder> list = orderService.selectList(query);
        String date = str(args, "date");
        LocalDate d = parseDate(date);
        List<HotelOrder> hit = new ArrayList<>();
        if (list != null)
        {
            for (HotelOrder o : list)
            {
                if (d == null || d.equals(HotelUtils.toLocalDate(o.getCheckInDate())))
                {
                    hit.add(o);
                }
            }
        }
        if (hit.isEmpty())
        {
            return (d == null ? "当前" : d.format(HotelUtils.DATE_FMT)) + "没有待入住的订单。";
        }
        StringBuilder sb = new StringBuilder("待入住共" + hit.size() + "单：");
        int shown = 0;
        for (HotelOrder o : hit)
        {
            if (shown++ >= MAX_ROWS)
            {
                break;
            }
            sb.append(o.getOrderNo())
                    .append("|").append(o.getContactName())
                    .append("|").append(md(o.getCheckInDate()))
                    .append("|").append(o.getTypeName())
                    .append("|").append(nvl(o.getRoomCount())).append("间；");
        }
        return trimTail(sb.toString());
    }

    // ------------------------------------------------------------------ 管理员

    private String businessOverview(JSONObject args)
    {
        LocalDate end = parseDate(str(args, "end"));
        LocalDate begin = parseDate(str(args, "begin"));
        if (end == null)
        {
            end = LocalDate.now();
        }
        if (begin == null)
        {
            begin = end.minusDays(6);
        }
        if (begin.isAfter(end))
        {
            LocalDate t = begin;
            begin = end;
            end = t;
        }

        java.sql.Date b = HotelUtils.toSqlDate(begin);
        java.sql.Date e = HotelUtils.toSqlDate(end);
        List<RevenueReportVo> rev = reportService.revenue(b, e);
        List<OccupancyReportVo> occ = reportService.occupancy(b, e);

        BigDecimal amount = BigDecimal.ZERO;
        int orders = 0;
        int nights = 0;
        if (rev != null)
        {
            for (RevenueReportVo v : rev)
            {
                amount = amount.add(v.getAmount() == null ? BigDecimal.ZERO : v.getAmount());
                orders += v.getOrderCount() == null ? 0 : v.getOrderCount();
                nights += v.getRoomNights() == null ? 0 : v.getRoomNights();
            }
        }

        StringBuilder sb = new StringBuilder();
        sb.append(begin.format(HotelUtils.DATE_FMT)).append("~").append(end.format(HotelUtils.DATE_FMT)).append("：");
        sb.append("营收").append(money(amount)).append("元，订单").append(orders).append("单，间夜").append(nights);

        if (occ != null && !occ.isEmpty())
        {
            BigDecimal sum = BigDecimal.ZERO;
            BigDecimal min = null;
            BigDecimal max = null;
            int totalRooms = 0;
            for (OccupancyReportVo v : occ)
            {
                BigDecimal rate = v.getRate() == null ? BigDecimal.ZERO : v.getRate();
                sum = sum.add(rate);
                min = (min == null || rate.compareTo(min) < 0) ? rate : min;
                max = (max == null || rate.compareTo(max) > 0) ? rate : max;
                totalRooms = v.getTotalRooms() == null ? totalRooms : v.getTotalRooms();
            }
            BigDecimal avg = sum.divide(new BigDecimal(occ.size()), 4, RoundingMode.HALF_UP);
            sb.append("；入住率均").append(pct(avg))
                    .append("（").append(pct(min)).append("~").append(pct(max)).append("）")
                    .append("；房间总数").append(totalRooms);
        }
        return sb.toString();
    }

    private String priceSetting()
    {
        HotelRoomType query = new HotelRoomType();
        query.setStatus("0");
        List<HotelRoomType> types = roomTypeService.selectList(query);
        StringBuilder sb = new StringBuilder("房型基准价：");
        if (types != null)
        {
            for (HotelRoomType t : types)
            {
                sb.append(t.getTypeName()).append(money(t.getBasePrice())).append("；");
            }
        }

        List<HotelPricePolicy> policies = priceService.selectPolicyList(new HotelPricePolicy());
        List<HotelPricePolicy> enabled = new ArrayList<>();
        if (policies != null)
        {
            for (HotelPricePolicy p : policies)
            {
                if ("0".equals(p.getStatus()))
                {
                    enabled.add(p);
                }
            }
        }
        sb.append(" 在用策略");
        if (enabled.isEmpty())
        {
            sb.append("：无（仅有周末自动上浮）。");
            return sb.toString();
        }
        sb.append("：");
        int shown = 0;
        for (HotelPricePolicy p : enabled)
        {
            if (shown++ >= 5)
            {
                break;
            }
            sb.append(p.getPolicyName() == null ? "未命名" : p.getPolicyName());
            if (p.getTypeName() != null)
            {
                sb.append("[").append(p.getTypeName()).append("]");
            }
            sb.append(adjustText(p));
            if (p.getWeekDays() != null && !p.getWeekDays().isEmpty())
            {
                sb.append(" 周").append(p.getWeekDays());
            }
            if (p.getStartDate() != null && p.getEndDate() != null)
            {
                sb.append(" ").append(md(p.getStartDate())).append("~").append(md(p.getEndDate()));
            }
            sb.append("；");
        }
        return trimTail(sb.toString());
    }

    private String adjustText(HotelPricePolicy p)
    {
        if (p.getAdjustValue() == null)
        {
            return "";
        }
        if ("1".equals(p.getAdjustType()))
        {
            BigDecimal v = p.getAdjustValue().multiply(new BigDecimal(100)).setScale(0, RoundingMode.HALF_UP);
            return (v.signum() >= 0 ? " 上浮" : " 下调") + v.abs() + "%";
        }
        return (p.getAdjustValue().signum() >= 0 ? " 加" : " 减") + p.getAdjustValue().abs() + "元";
    }

    // ------------------------------------------------------------------ 小工具

    private String str(JSONObject args, String key)
    {
        if (args == null)
        {
            return null;
        }
        Object v = args.get(key);
        if (v == null)
        {
            return null;
        }
        String s = String.valueOf(v).trim();
        return s.isEmpty() ? null : s;
    }

    private LocalDate parseDate(String text)
    {
        if (text == null)
        {
            return null;
        }
        try
        {
            return LocalDate.parse(text.trim(), HotelUtils.DATE_FMT);
        }
        catch (Exception e)
        {
            return null;
        }
    }

    /** yyyy-MM-dd -> MM-dd，省 token */
    private String md(java.util.Date date)
    {
        String s = HotelUtils.format(date);
        return s == null ? "-" : (s.length() > 5 ? s.substring(5) : s);
    }

    private String money(BigDecimal v)
    {
        if (v == null)
        {
            return "0";
        }
        return v.setScale(0, RoundingMode.HALF_UP).toPlainString();
    }

    private String pct(BigDecimal rate)
    {
        if (rate == null)
        {
            return "0%";
        }
        BigDecimal r = rate.abs().compareTo(BigDecimal.ONE) <= 0
                ? rate.multiply(new BigDecimal(100))
                : rate;
        return r.setScale(1, RoundingMode.HALF_UP).toPlainString() + "%";
    }

    private String nvl(Integer v)
    {
        return v == null ? "0" : String.valueOf(v);
    }

    private int toInt(String s, int def)
    {
        try
        {
            return Integer.parseInt(s);
        }
        catch (Exception e)
        {
            return def;
        }
    }

    private String shorten(String s, int max)
    {
        if (s == null)
        {
            return "";
        }
        String t = s.replace("\n", " ").trim();
        return t.length() <= max ? t : t.substring(0, max) + "…";
    }

    private String trimTail(String s)
    {
        return s.endsWith("；") ? s.substring(0, s.length() - 1) : s;
    }

    private String safeMsg(String msg)
    {
        if (msg == null || msg.isEmpty())
        {
            return "数据查询异常，请稍后重试";
        }
        return msg.length() > 60 ? msg.substring(0, 60) : msg;
    }

    private String orderStatusText(String status)
    {
        if (status == null)
        {
            return "未知";
        }
        switch (status)
        {
            case "0":
                return "待支付";
            case "1":
                return "待入住";
            case "2":
                return "已入住";
            case "3":
                return "已退房";
            case "4":
                return "已取消";
            case "5":
                return "已超时";
            default:
                return "未知";
        }
    }
}