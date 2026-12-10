package com.ruoyi.system.hotel.assistant.service;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONArray;
import com.alibaba.fastjson2.JSONObject;
import com.ruoyi.common.core.exception.ServiceException;
import com.ruoyi.common.redis.service.RedisService;
import com.ruoyi.common.security.utils.SecurityUtils;
import com.ruoyi.system.hotel.assistant.config.HotelAiProperties;
import com.ruoyi.system.hotel.assistant.domain.AssistantChatForm;
import com.ruoyi.system.hotel.assistant.domain.AssistantMessage;
import com.ruoyi.system.hotel.assistant.domain.AssistantReplyVo;
import com.ruoyi.system.hotel.assistant.domain.AssistantSession;
import com.ruoyi.system.hotel.domain.HotelFaq;
import com.ruoyi.system.hotel.domain.vo.HotelAvailabilityVo;
import com.ruoyi.system.hotel.service.HotelFaqService;
import com.ruoyi.system.hotel.service.HotelOrderService;
import com.ruoyi.system.hotel.util.HotelUtils;

/**
 * 酒店智能助手编排服务
 *
 * <p>一次对话的判定顺序（越靠前越省钱）：</p>
 * <ol>
 *   <li>规则直答：FAQ 关键词、带明确日期的房态查询、前台“房态/待入住”，命中即 0 token</li>
 *   <li>答案缓存：同角色+同用户+同问题 60 秒内复用上次答案</li>
 *   <li>大模型：按角色裁剪后的 3 个工具，最多 2 轮工具调用</li>
 * </ol>
 *
 * <p>省钱设计：system prompt 与 tools 完全静态（不含日期等变量），动态信息放 user 消息，
 * 这样同一角色的请求前缀保持一致，能吃满 DeepSeek 的 prefix cache 折扣。</p>
 */
@Service
public class HotelAssistantService
{
    private static final Logger log = LoggerFactory.getLogger(HotelAssistantService.class);

    /** 政策类关键词，命中即直接返回 FAQ 答案，不消耗 token */
    private static final List<String> POLICY_KEYWORDS = Arrays.asList(
            "早餐", "押金", "宠物", "停车", "发票", "加床", "儿童", "wifi", "WiFi", "WIFI",
            "入住时间", "退房时间", "取消", "退款", "洗漱", "空调", "行李");

    private static final Pattern P_ISO = Pattern.compile("(20\\d{2})[-/年](\\d{1,2})[-/月](\\d{1,2})[日号]?");
    private static final Pattern P_MD = Pattern.compile("(\\d{1,2})[-/月](\\d{1,2})[日号]?");

    private static final String SYSTEM_GUEST = "你是酒店住客助手。"
            + "规则：1.房型余量、房价、订单状态必须调用工具查询，不得编造数字；2.政策问题调用政策检索，只依据返回内容回答，检索不到就说没有该规定；"
            + "3.回答不超过80字，先给结论，必要时附一条建议；4.不透露营收、成本、其他客人的信息；"
            + "5.涉及改单、取消、退款等操作，引导用户到订单页办理或联系前台。";

    private static final String SYSTEM_RECEPTION = "你是酒店前台助手。"
            + "规则：1.房态、待入住订单必须调用工具查询，不得编造；2.不提供定价策略、营收分析、成本数据；"
            + "3.回答不超过80字，多条信息用短列表；4.涉及办理入住、换房、退房等动作，提示到对应页面操作；"
            + "5.客人隐私只回必要字段。";

    private static final String SYSTEM_ADMIN = "你是酒店经营分析助手。"
            + "规则：1.营收、入住率、房价必须调用工具查询，不得估算；2.给出可执行的调价建议并说明依据（供需、入住率、竞品价位缺省不臆测）；"
            + "3.建议控制在3条以内、每条一句话；4.结尾提示“建议仅供参考，正式调价请在房价策略页人工确认”；5.不输出客人个人信息。";

    private static final String TOOL_GUEST = "["
            + "{\"type\":\"function\",\"function\":{\"name\":\"query_room_availability\",\"description\":\"查询指定日期各房型剩余间数与均价\","
            + "\"parameters\":{\"type\":\"object\",\"properties\":{"
            + "\"checkInDate\":{\"type\":\"string\",\"description\":\"入住日期 yyyy-MM-dd\"},"
            + "\"checkOutDate\":{\"type\":\"string\",\"description\":\"离店日期 yyyy-MM-dd\"}},"
            + "\"required\":[\"checkInDate\",\"checkOutDate\"]}}},"
            + "{\"type\":\"function\",\"function\":{\"name\":\"query_my_orders\",\"description\":\"查询当前住客本人的订单\","
            + "\"parameters\":{\"type\":\"object\",\"properties\":{"
            + "\"orderStatus\":{\"type\":\"string\",\"description\":\"可选：0待支付 1待入住 2已入住 3已退房 4已取消\"}}}}}," 
            + "{\"type\":\"function\",\"function\":{\"name\":\"search_hotel_policy\",\"description\":\"检索酒店政策问答（早餐、押金、退房、宠物、停车等）\","
            + "\"parameters\":{\"type\":\"object\",\"properties\":{"
            + "\"keyword\":{\"type\":\"string\",\"description\":\"关键词，如 早餐 / 押金 / 退房\"}},"
            + "\"required\":[\"keyword\"]}}}"
            + "]";

    private static final String TOOL_RECEPTION = "["
            + "{\"type\":\"function\",\"function\":{\"name\":\"query_room_status_board\",\"description\":\"当前房态总览：空闲/在住/待清扫/维修间数与房号\","
            + "\"parameters\":{\"type\":\"object\",\"properties\":{}}}},"
            + "{\"type\":\"function\",\"function\":{\"name\":\"query_pending_checkin_orders\",\"description\":\"待入住订单列表\","
            + "\"parameters\":{\"type\":\"object\",\"properties\":{"
            + "\"date\":{\"type\":\"string\",\"description\":\"可选，入住日期 yyyy-MM-dd，不传表示全部待入住\"}}}}},"
            + "{\"type\":\"function\",\"function\":{\"name\":\"query_room_availability\",\"description\":\"查询指定日期各房型剩余间数\","
            + "\"parameters\":{\"type\":\"object\",\"properties\":{"
            + "\"checkInDate\":{\"type\":\"string\"},\"checkOutDate\":{\"type\":\"string\"}},"
            + "\"required\":[\"checkInDate\",\"checkOutDate\"]}}}"
            + "]";

    private static final String TOOL_ADMIN = "["
            + "{\"type\":\"function\",\"function\":{\"name\":\"query_business_overview\",\"description\":\"查询区间营收、订单数、间夜与入住率\","
            + "\"parameters\":{\"type\":\"object\",\"properties\":{"
            + "\"begin\":{\"type\":\"string\",\"description\":\"开始日期 yyyy-MM-dd\"},"
            + "\"end\":{\"type\":\"string\",\"description\":\"结束日期 yyyy-MM-dd\"}},"
            + "\"required\":[\"begin\",\"end\"]}}},"
            + "{\"type\":\"function\",\"function\":{\"name\":\"query_price_setting\",\"description\":\"查询各房型基准价与在用的房价策略\","
            + "\"parameters\":{\"type\":\"object\",\"properties\":{}}}},"
            + "{\"type\":\"function\",\"function\":{\"name\":\"query_room_availability\",\"description\":\"查询指定日期各房型剩余间数，用于判断未来供需\","
            + "\"parameters\":{\"type\":\"object\",\"properties\":{"
            + "\"checkInDate\":{\"type\":\"string\"},\"checkOutDate\":{\"type\":\"string\"}},"
            + "\"required\":[\"checkInDate\",\"checkOutDate\"]}}}"
            + "]";

    private static final JSONArray TOOLS_GUEST = JSON.parseArray(TOOL_GUEST);
    private static final JSONArray TOOLS_RECEPTION = JSON.parseArray(TOOL_RECEPTION);
    private static final JSONArray TOOLS_ADMIN = JSON.parseArray(TOOL_ADMIN);

    @Autowired
    private HotelAiProperties props;

    @Autowired
    private DeepSeekClient aiClient;

    @Autowired
    private HotelAssistantToolService toolService;

    @Autowired
    private HotelFaqService faqService;

    @Autowired
    private HotelOrderService orderService;

    @Autowired
    private RedisService redisService;

    // ================================================================== 对外入口

    /**
     * 处理一次提问
     */
    public AssistantReplyVo chat(AssistantChatForm form)
    {
        return chat(form, null);
    }

    public AssistantReplyVo chat(AssistantChatForm form, Consumer<String> output)
    {
        String role = currentRole();
        String message = normalize(form.getMessage());
        Long userId = SecurityUtils.getUserId();
        String sessionId = isBlank(form.getSessionId()) ? newId() : form.getSessionId().trim();

        AssistantSession session = loadSession(userId, sessionId, role);

        if ("guest".equals(role))
        {
            AssistantReplyVo recommendation = recommend(message, session);
            if (recommendation != null)
            {
                saveTurn(userId, session, message, recommendation.getAnswer());
                return recommendation;
            }
            // 交给大模型前先把能解析的槽位落盘，模型答完后仍能挂上房型卡片
            fillSlots(message, session);
        }

        // 1. 规则直答（0 token）
        String rule = ruleReply(role, message, session);
        if (rule != null)
        {
            saveTurn(userId, session, message, rule);
            return new AssistantReplyVo(sessionId, rule, "rule", Collections.<String>emptyList());
        }

        // 2. 答案缓存
        String cacheKey = answerCacheKey(role, userId, message, session);
        if (props.getAnswerCacheSeconds() > 0)
        {
            String cached = redisService.getCacheObject(cacheKey);
            if (!isBlank(cached))
            {
                saveTurn(userId, session, message, cached);
                return new AssistantReplyVo(sessionId, cached, "cache", Collections.<String>emptyList());
            }
        }

        // 3. 模型
        if (!props.isEnabled() || !props.configured())
        {
            String tip = notConfiguredText();
            saveTurn(userId, session, message, tip);
            return new AssistantReplyVo(sessionId, tip, "fallback", Collections.<String>emptyList());
        }
        if (overBudget())
        {
            String tip = "今天的智能助手调用额度已用完，明天自动恢复。你可以直接问房态、房价或订单，或联系前台协助。";
            saveTurn(userId, session, message, tip);
            return new AssistantReplyVo(sessionId, tip, "fallback", Collections.<String>emptyList());
        }

        List<String> used = new ArrayList<>();
        String answer;
        try
        {
            answer = askModel(role, session, message, userId, used, output);
        }
        catch (ServiceException e)
        {
            log.warn("酒店助手模型调用失败：{}", e.getMessage());
            answer = "抱歉，" + e.getMessage() + "。你可以稍后再试，或直接联系前台。";
        }

        saveTurn(userId, session, message, answer);
        if (props.getAnswerCacheSeconds() > 0 && !answer.startsWith("抱歉，"))
        {
            redisService.setCacheObject(cacheKey, answer, (long) props.getAnswerCacheSeconds(), TimeUnit.SECONDS);
        }
        AssistantReplyVo reply = new AssistantReplyVo(sessionId, answer, "ai", used);
        reply.setRooms(roomsForModelReply(role, session, used));
        return reply;
    }

    /**
     * 大模型回答后补挂房型卡片：模型调用过房态工具、且会话里已有完整日期时才生成
     */
    private List<Map<String, Object>> roomsForModelReply(String role, AssistantSession session, List<String> usedTools)
    {
        if (!"guest".equals(role) || usedTools == null || !usedTools.contains("query_room_availability")) return null;
        try
        {
            if (isBlank(session.getCheckInDate()) || isBlank(session.getCheckOutDate())) return null;
            LocalDate in = LocalDate.parse(session.getCheckInDate());
            LocalDate out = LocalDate.parse(session.getCheckOutDate());
            int guests = session.getGuests() == null ? 1 : session.getGuests();
            if (in.isBefore(LocalDate.now()) || !out.isAfter(in) || guests < 1 || guests > 10) return null;
            List<Map<String, Object>> cards = buildCards(session, in, out, guests);
            return cards.isEmpty() ? null : cards;
        }
        catch (Exception e)
        {
            return null;
        }
    }

    /**
     * 进入页面时的推荐提问，按角色给 3 条
     */
    public List<String> suggestions()
    {
        String role = currentRole();
        LocalDate d = LocalDate.now().plusDays(3);
        String md = d.toString();
        if ("reception".equals(role))
        {
            return Arrays.asList("现在还剩几间空房？", "今天有哪些待入住订单？", "哪几间房待清扫？");
        }
        if ("admin".equals(role))
        {
            return Arrays.asList("帮我分析下周的调价策略", "最近7天的入住率和营收怎么样？", "周末房价要不要上调？");
        }
        return Arrays.asList(md + "住一晚还有哪些房型？", "明天两个人住两晚，预算600元，推荐房型", "我的订单现在是什么状态？");
    }

    /**
     * 今日 token 用量，便于控制成本
     */
    public Map<String, Object> usage()
    {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("date", LocalDate.now().format(HotelUtils.DATE_FMT));
        map.put("tokens", aiClient.todayTokens());
        map.put("budget", aiClient.dailyBudget());
        map.put("model", props.getModel());
        map.put("configured", props.configured());
        return map;
    }

    /**
     * 清空会话（前端“新对话”按钮）
     */
    public void reset(String sessionId)
    {
        if (isBlank(sessionId))
        {
            return;
        }
        redisService.deleteObject(sessionKey(SecurityUtils.getUserId(), sessionId));
    }

    // ================================================================== 规则直答

    private String ruleReply(String role, String message, AssistantSession session)
    {
        if ("reception".equals(role))
        {
            return receptionRule(message);
        }
        if ("admin".equals(role))
        {
            // 经营分析必须由模型完成，这里不拦截
            return null;
        }
        return guestRule(message, session);
    }

    private String guestRule(String message, AssistantSession session)
    {
        // 政策问题：短句 + 命中关键词，直接给答案
        if (message.length() <= 24)
        {
            for (String kw : POLICY_KEYWORDS)
            {
                if (message.contains(kw))
                {
                    List<HotelFaq> list = faqService.search(kw);
                    if (list != null && !list.isEmpty())
                    {
                        HotelFaq f = list.get(0);
                        if (!isBlank(f.getAnswer()))
                        {
                            return f.getAnswer().trim();
                        }
                    }
                }
            }
        }

        return null;
    }

    private static final Pattern GUESTS = Pattern.compile("([0-9]{1,2}|[一二两三四五六七八九十]{1,2})个?\\s*[人位]");
    private static final Pattern NIGHTS = Pattern.compile("([0-9]{1,3}|[一二两三四五六七八九十]{1,2})晚");

    /** 预算前缀式：预算两千、不超过 1500、控制在2千 */
    private static final Pattern BUDGET_PREFIX = Pattern.compile(
            "(?:预算|不超过|最多|低于|不高于|控制在)\\s*(?:为|是|在)?\\s*"
                    + "([0-9]{1,8}(?:\\.[0-9]{1,2})?|[零一二两三四五六七八九十百千万]{1,8})\\s*(千|万|k|K)?");

    /** 预算后缀式：600元、2千块、两千块 */
    private static final Pattern BUDGET_SUFFIX = Pattern.compile(
            "([0-9]{1,8}(?:\\.[0-9]{1,2})?|[零一二两三四五六七八九十百千万]{1,8})\\s*(千|万|k|K)"
                    + "|([0-9]{1,8}(?:\\.[0-9]{1,2})?|[零一二两三四五六七八九十百千万]{1,8})\\s*(?:元|块)");

    /** 出现这些词说明用户提到了预算，即使解析失败也不能沿用旧预算 */
    private static final Pattern BUDGET_HINT = Pattern.compile("预算|以内|不超过|最多|低于|不高于|元|块|千|万");

    /** 柔性表述交给大模型，规则直答只接结构化查询 */
    private static final Pattern FLEXIBLE = Pattern.compile(
            "推荐|建议|哪个|哪种|适合|帮我|帮忙|看看|怎么样|如何|最好|性价比|便宜点|贵一点|随便|参考|纠结|选哪|挑一|为什么");

    private static final Pattern ROOM_INTENT = Pattern.compile(
            "房型|房价|空房|有房|有没有房|可订|能订|订房|房间|剩余|还剩|住.{0,2}晚|多少钱|价格|大床|双床");

    private static final Pattern FOLLOW_UP = Pattern.compile(
            "还有|别的|换一个|换成|其他房型|便宜|更贵|再加|加一晚|少一晚|大床|双床|不限|这些|那晚");

    /** 日期区间：12月15-16日、12/15至12/16、12月15日-16日 */
    private static final Pattern DATE_RANGE = Pattern.compile(
            "(\\d{1,2})\\s*(?:月|/)\\s*(\\d{1,2})\\s*[日号]?\\s*(?:-|~|～|—|－|至|到)\\s*"
                    + "(?:(\\d{1,2})\\s*(?:月|/)\\s*)?(\\d{1,2})\\s*[日号]?");

    private Integer quantity(Pattern pattern, String message)
    {
        Matcher match = pattern.matcher(message);
        if (!match.find()) return null;
        return parseAmount(match.group(1), null);
    }

    /** 阿拉伯数字 / 中文数字统一转成整数，支持 千 / 万 / k */
    private Integer parseAmount(String token, String unit)
    {
        if (token == null || token.isEmpty()) return null;
        long value;
        if (token.matches("[0-9]+(\\.[0-9]{1,2})?"))
        {
            value = Math.round(Double.parseDouble(token));
        }
        else
        {
            Long cn = chineseNumber(token);
            if (cn == null) return null;
            value = cn;
        }
        if ("千".equals(unit) || "k".equalsIgnoreCase(unit)) value *= 1000;
        else if ("万".equals(unit)) value *= 10000;
        if (value <= 0 || value > Integer.MAX_VALUE) return null;
        return (int) value;
    }

    /** 中文数字转整数，兼容“一千五=1500”“两百五=250”这类口语 */
    private Long chineseNumber(String s)
    {
        String t = s.replace("两", "二");
        long total = 0, section = 0, number = 0, lastUnit = 1;
        for (char c : t.toCharArray())
        {
            int d = "零一二三四五六七八九".indexOf(c);
            if (d >= 0)
            {
                number = d;
                continue;
            }
            long unit;
            if (c == '十') unit = 10;
            else if (c == '百') unit = 100;
            else if (c == '千') unit = 1000;
            else if (c == '万')
            {
                total += (section + number) * 10000;
                section = 0;
                number = 0;
                lastUnit = 1;
                continue;
            }
            else
            {
                return null;
            }
            section += (number == 0 ? 1 : number) * unit;
            number = 0;
            lastUnit = unit;
        }
        if (number > 0 && number < 10 && lastUnit >= 100) number = number * lastUnit / 10;
        return total + section + number;
    }

    /** 把“12月15-16日”补成“12月15日 12月16日”，让日期解析拿到起止两天 */
    private String expandDateRange(String message)
    {
        Matcher m = DATE_RANGE.matcher(message);
        StringBuffer sb = new StringBuffer();
        while (m.find())
        {
            String endMonth = m.group(3) == null ? m.group(1) : m.group(3);
            m.appendReplacement(sb, m.group(1) + "月" + m.group(2) + "日 " + endMonth + "月" + m.group(4) + "日");
        }
        m.appendTail(sb);
        return sb.toString();
    }

    /** 解析预算，解析不出来返回 null */
    private Integer extractBudget(String message)
    {
        Matcher m = BUDGET_PREFIX.matcher(message);
        if (m.find())
        {
            Integer v = parseAmount(m.group(1), m.group(2));
            if (v != null) return v;
        }
        m = BUDGET_SUFFIX.matcher(message);
        if (m.find())
        {
            return m.group(1) != null ? parseAmount(m.group(1), m.group(2)) : parseAmount(m.group(3), null);
        }
        return null;
    }

    /** 补全人数、预算、床型槽位：规则直答与大模型回答共用同一份解析结果 */
    private void fillSlots(String message, AssistantSession session)
    {
        Integer people = quantity(GUESTS, message);
        if (people != null && people >= 1 && people <= 10) session.setGuests(people);
        if (message.contains("床型不限") || (message.contains("大床") && message.contains("双床"))) session.setBedType(null);
        else if (message.contains("大床")) session.setBedType("1");
        else if (message.contains("双床")) session.setBedType("2");
        boolean unlimited = message.contains("预算不限") || message.contains("不限预算") || message.contains("不限制预算");
        Integer limit = extractBudget(message);
        if (unlimited) session.setBudget(null);
        else if (limit != null) session.setBudget(limit);
        else if (BUDGET_HINT.matcher(message).find()) session.setBudget(null);
    }

    /** 按会话槽位组装可预订卡片，规则直答与模型回答共用 */
    private List<Map<String, Object>> buildCards(AssistantSession session, LocalDate in, LocalDate out, int guests)
    {
        List<HotelAvailabilityVo> available = orderService.availability(HotelUtils.toSqlDate(in), HotelUtils.toSqlDate(out));
        List<Map<String, Object>> cards = new ArrayList<>();
        for (HotelAvailabilityVo room : available)
        {
            if (session.getBedType() != null && !session.getBedType().equals(room.getBedType())) continue;
            int capacity = room.getMaxOccupancy() == null ? 2 : room.getMaxOccupancy();
            if (capacity < 1 || room.getTotalPrice() == null) continue;
            int count = (guests + capacity - 1) / capacity;
            if (count > 5 || count > room.getAvailableRooms()) continue;
            java.math.BigDecimal total = room.getTotalPrice().multiply(java.math.BigDecimal.valueOf(count));
            if (session.getBudget() != null && total.compareTo(java.math.BigDecimal.valueOf(session.getBudget())) > 0) continue;
            cards.add(Map.of("typeId", room.getTypeId(), "typeName", room.getTypeName(), "total", total,
                    "start", in.toString(), "end", out.toString(), "people", guests, "count", count, "nights", room.getNights(),
                    "available", room.getAvailableRooms()));
        }
        cards.sort(java.util.Comparator.comparing(card -> (java.math.BigDecimal) card.get("total")));
        return cards.stream().limit(5).toList();
    }

    private AssistantReplyVo recommend(String message, AssistantSession session)
    {
        if (message.matches(".*(订单|退房|续住|取消|退款|早餐|停车|发票).*")) return null;
        // 柔性表述（推荐、比较、帮我选）交给大模型；规则直答只接结构化查询
        if (FLEXIBLE.matcher(message).find()) return null;

        String expanded = expandDateRange(message);
        List<LocalDate> dates = extractDates(expanded);
        Integer nights = quantity(NIGHTS, message);
        boolean followUp = dates.isEmpty() && !isBlank(session.getCheckInDate()) && FOLLOW_UP.matcher(message).find();
        boolean budgetMentioned = BUDGET_HINT.matcher(message).find();
        if (dates.isEmpty() && !followUp) return null;
        if (dates.isEmpty() && !ROOM_INTENT.matcher(message).find()) return null;
        if (!dates.isEmpty() && !ROOM_INTENT.matcher(message).find() && nights == null && !budgetMentioned) return null;

        LocalDate in;
        LocalDate out;
        if (dates.isEmpty())
        {
            try
            {
                in = LocalDate.parse(session.getCheckInDate());
                LocalDate base = isBlank(session.getCheckOutDate()) ? in.plusDays(1) : LocalDate.parse(session.getCheckOutDate());
                if (message.contains("少一晚")) out = base.minusDays(1);
                else if (message.contains("加一晚") || message.contains("再加一晚")) out = base.plusDays(1);
                else out = base;
            }
            catch (Exception e)
            {
                return null;
            }
        }
        else
        {
            in = dates.get(0);
            out = dates.size() > 1 ? dates.get(1) : in.plusDays(nights == null ? 1 : nights);
        }
        if (in.isBefore(LocalDate.now()) || !out.isAfter(in) || out.isAfter(in.plusDays(90)))
        {
            return new AssistantReplyVo(session.getSessionId(), "请提供从今天起、连续 1 至 90 晚的入住和离店日期。", "rule", List.of());
        }
        fillSlots(message, session);
        int guests = session.getGuests() == null ? 1 : session.getGuests();
        if (guests < 1 || guests > 10)
        {
            return new AssistantReplyVo(session.getSessionId(), "在线预订支持 1 至 10 位住客，请调整人数。", "rule", List.of());
        }
        session.setCheckInDate(in.toString());
        session.setCheckOutDate(out.toString());
        if (session.getBudget() != null && (message.contains("每晚") || message.contains("一晚预算")))
        {
            session.setBudget((int) Math.min(Integer.MAX_VALUE,
                    (long) session.getBudget() * (out.toEpochDay() - in.toEpochDay())));
        }

        List<Map<String, Object>> cards = buildCards(session, in, out, guests);
        String basis = in + " 入住，" + out + " 离店，" + guests + " 人"
                + (session.getBudget() == null ? "" : "，总预算 " + session.getBudget() + " 元");
        String answer = basis + (cards.isEmpty() ? "。暂无匹配房型，可调整日期或预算。" : "。以下按总价从低到高排列。");
        AssistantReplyVo reply = new AssistantReplyVo(session.getSessionId(), answer, "rule", List.of("query_room_availability"));
        reply.setRooms(cards);
        return reply;
    }

    private String receptionRule(String message)
    {
        if (message.contains("待入住") || message.contains("待办入住") || message.contains("预抵"))
        {
            return toolService.execute("reception", "query_pending_checkin_orders", new JSONObject(), null, new AssistantSession());
        }
        if (message.contains("房态") || message.contains("空房") || message.contains("还剩几间")
                || message.contains("空闲") || message.contains("待清扫") || message.contains("清扫"))
        {
            return toolService.execute("reception", "query_room_status_board", new JSONObject(), null, new AssistantSession());
        }
        return null;
    }

    // ================================================================== 模型调用

    private String askModel(String role, AssistantSession session, String message, Long userId, List<String> usedTools, Consumer<String> output)
    {
        JSONArray tools = toolsFor(role);
        String model = "admin".equals(role) ? props.getModelAdmin() : props.getModel();

        List<JSONObject> messages = new ArrayList<>();
        messages.add(msg("system", systemPrompt(role)));
        List<AssistantMessage> history = session.getHistory();
        if (history != null)
        {
            for (AssistantMessage m : history)
            {
                if (!isBlank(m.getContent()))
                {
                    messages.add(msg(m.getRole(), m.getContent()));
                }
            }
        }
        messages.add(msg("user", userPrompt(session, message)));

        int maxRounds = Math.max(1, props.getMaxToolRounds());
        for (int round = 0; round <= maxRounds; round++)
        {
            boolean lastRound = round == maxRounds;
            JSONObject resp = aiClient.chat(model, messages, lastRound ? null : tools,
                    props.getMaxTokens(), props.getTemperature(), output);
            JSONObject choice = firstChoice(resp);
            if (choice == null || choice.getJSONObject("message") == null)
            {
                return "我暂时没有查到相关信息，建议联系前台确认。";
            }
            JSONObject answerObj = choice.getJSONObject("message");
            JSONArray toolCalls = answerObj.getJSONArray("tool_calls");
            if (toolCalls == null || toolCalls.isEmpty())
            {
                String content = answerObj.getString("content");
                if (!isBlank(content))
                {
                    return content.trim();
                }
                if ("length".equals(choice.getString("finish_reason")))
                {
                    return "回答被长度限制截断了，可以问得更具体一点（比如指定某一天、某个房型），我再答一次。";
                }
                return "我暂时没有查到相关信息，建议联系前台确认。";
            }

            // 回写 assistant 的 tool_calls，DeepSeek 要求原样带回
            JSONObject assistantMsg = new JSONObject();
            assistantMsg.put("role", "assistant");
            assistantMsg.put("content", isBlank(choice.getString("content")) ? "" : choice.getString("content"));
            assistantMsg.put("tool_calls", toolCalls);
            messages.add(assistantMsg);

            for (int i = 0; i < toolCalls.size(); i++)
            {
                JSONObject call = toolCalls.getJSONObject(i);
                JSONObject fn = call.getJSONObject("function");
                String name = fn == null ? null : fn.getString("name");
                JSONObject args = parseArgs(fn == null ? null : fn.getString("arguments"));
                String result = toolService.execute(role, name, args, userId, session);

                if (name != null && !usedTools.contains(name))
                {
                    usedTools.add(name);
                }
                JSONObject toolMsg = new JSONObject();
                toolMsg.put("role", "tool");
                toolMsg.put("tool_call_id", call.getString("id"));
                toolMsg.put("content", result);
                messages.add(toolMsg);
            }
        }
        return "这个问题需要更多信息才能判断，可以补充日期或具体需求再问我。";
    }


    /**
     * 取 choices[0]，保留 finish_reason 用于判断是否被 max_tokens 截断
     */
    private JSONObject firstChoice(JSONObject resp)
    {
        return aiClient.firstChoice(resp);
    }

    private String systemPrompt(String role)
    {
        if ("reception".equals(role))
        {
            return SYSTEM_RECEPTION;
        }
        if ("admin".equals(role))
        {
            return SYSTEM_ADMIN;
        }
        return SYSTEM_GUEST;
    }

    private JSONArray toolsFor(String role)
    {
        if ("reception".equals(role))
        {
            return TOOLS_RECEPTION;
        }
        if ("admin".equals(role))
        {
            return TOOLS_ADMIN;
        }
        return TOOLS_GUEST;
    }

    /**
     * 动态信息全部塞进 user 消息，保证 system+tools 前缀稳定，命中 prefix cache
     */
    private String userPrompt(AssistantSession session, String message)
    {
        StringBuilder sb = new StringBuilder();
        sb.append("今天 ").append(LocalDate.now().format(HotelUtils.DATE_FMT)).append("。");
        if (!isBlank(session.getCheckInDate()))
        {
            sb.append("已知入住").append(session.getCheckInDate())
                    .append(" 离店").append(isBlank(session.getCheckOutDate()) ? "-" : session.getCheckOutDate()).append("。");
        }
        if (session.getGuests() != null)
        {
            sb.append("已知人数").append(session.getGuests()).append("人。");
        }
        if (session.getBudget() != null)
        {
            sb.append("已知总预算").append(session.getBudget()).append("元。");
        }
        sb.append("问题：").append(message);
        return sb.toString();
    }

    private JSONObject msg(String role, String content)
    {
        JSONObject o = new JSONObject();
        o.put("role", role);
        o.put("content", content);
        return o;
    }

    private JSONObject parseArgs(String raw)
    {
        if (isBlank(raw))
        {
            return new JSONObject();
        }
        try
        {
            JSONObject o = JSON.parseObject(raw);
            return o == null ? new JSONObject() : o;
        }
        catch (Exception e)
        {
            return new JSONObject();
        }
    }

    // ================================================================== 角色与角色判定

    private String currentRole()
    {
        Set<String> roles;
        try
        {
            roles = SecurityUtils.getLoginUser().getRoles();
        }
        catch (Exception e)
        {
            return "guest";
        }
        if (roles == null)
        {
            return "guest";
        }
        if (roles.contains("admin") || roles.contains("hotel_admin"))
        {
            return "admin";
        }
        if (roles.contains("reception"))
        {
            return "reception";
        }
        return "guest";
    }

    // ================================================================== 会话存取

    private AssistantSession loadSession(Long userId, String sessionId, String role)
    {
        String key = sessionKey(userId, sessionId);
        String json = safeGetString(key);
        AssistantSession session = null;
        if (!isBlank(json))
        {
            try
            {
                session = JSON.parseObject(json, AssistantSession.class);
            }
            catch (Exception e)
            {
                log.warn("会话反序列化失败，重建会话：{}", e.getMessage());
            }
        }
        if (session == null)
        {
            session = new AssistantSession();
            session.setSessionId(sessionId);
            session.setRole(role);
            session.setHistory(new ArrayList<AssistantMessage>());
        }
        if (!role.equals(session.getRole()))
        {
            // 角色切换（换账号/换身份）时丢弃旧上下文，避免权限串味
            session.setRole(role);
            session.setHistory(new ArrayList<AssistantMessage>());
            session.setCheckInDate(null);
            session.setCheckOutDate(null);
            session.setBudget(null);
            session.setGuests(null);
            session.setBedType(null);
        }
        return session;
    }

    private void saveTurn(Long userId, AssistantSession session, String question, String answer)
    {
        List<AssistantMessage> history = session.getHistory();
        if (history == null)
        {
            history = new ArrayList<>();
            session.setHistory(history);
        }
        history.add(new AssistantMessage("user", question));
        history.add(new AssistantMessage("assistant", answer));
        int keep = Math.max(2, props.getHistoryLimit());
        while (history.size() > keep)
        {
            history.remove(0);
        }
        session.setUpdateTime(System.currentTimeMillis());
        try
        {
            redisService.setCacheObject(sessionKey(userId, session.getSessionId()), JSON.toJSONString(session),
                    (long) Math.max(5, props.getSessionTimeoutMinutes()), TimeUnit.MINUTES);
        }
        catch (Exception e)
        {
            log.warn("保存助手会话失败：{}", e.getMessage());
        }
    }

    private String sessionKey(Long userId, String sessionId)
    {
        return "hotel:ai:session:" + userId + ":" + sessionId;
    }

    private String answerCacheKey(String role, Long userId, String message, AssistantSession session)
    {
        String raw = role + "|" + userId + "|" + message + "|" + nvl(session.getCheckInDate()) + "|" + nvl(session.getCheckOutDate());
        return "hotel:ai:ans:" + Integer.toHexString(raw.hashCode());
    }

    // ================================================================== token 计量

    private boolean overBudget()
    {
        return aiClient.overBudget();
    }

    private String safeGetString(String key)
    {
        try
        {
            return redisService.getCacheObject(key);
        }
        catch (Exception e)
        {
            log.debug("读取缓存失败：{}", e.getMessage());
            return null;
        }
    }

    // ================================================================== 杂项

    private String notConfiguredText()
    {
        return "智能助手还没配置 DeepSeek API Key，暂时只能回答固定政策问题。"
                + "请在配置项 hotel.ai.api-key 中填入密钥（或设置环境变量 HOTEL_AI_API_KEY）后重启服务。";
    }

    private List<LocalDate> extractDates(String message)
    {
        List<LocalDate> result = new ArrayList<>();
        String rest = message;

        Matcher m = P_ISO.matcher(rest);
        while (m.find())
        {
            try
            {
                result.add(LocalDate.of(Integer.parseInt(m.group(1)), Integer.parseInt(m.group(2)), Integer.parseInt(m.group(3))));
            }
            catch (Exception ignored)
            {
                // 非法日期忽略
            }
        }
        rest = m.replaceAll(" ");

        LocalDate today = LocalDate.now();
        if (rest.contains("大后天"))
        {
            result.add(today.plusDays(3));
            rest = rest.replace("大后天", " ");
        }
        if (rest.contains("后天"))
        {
            result.add(today.plusDays(2));
            rest = rest.replace("后天", " ");
        }
        if (rest.contains("明天") || rest.contains("明晚"))
        {
            result.add(today.plusDays(1));
            rest = rest.replace("明天", " ").replace("明晚", " ");
        }
        if (rest.contains("今天") || rest.contains("今晚"))
        {
            result.add(today);
            rest = rest.replace("今天", " ").replace("今晚", " ");
        }

        Matcher m2 = P_MD.matcher(rest);
        while (m2.find())
        {
            int month = Integer.parseInt(m2.group(1));
            int day = Integer.parseInt(m2.group(2));
            if (month >= 1 && month <= 12 && day >= 1 && day <= 31)
            {
                try
                {
                    result.add(LocalDate.of(today.getYear(), month, day));
                }
                catch (Exception ignored)
                {
                    // 忽略
                }
            }
        }
        return result;
    }

    private String normalize(String message)
    {
        if (message == null)
        {
            throw new ServiceException("请输入要咨询的内容");
        }
        String m = message.trim();
        if (m.isEmpty())
        {
            throw new ServiceException("请输入要咨询的内容");
        }
        // 超长内容直接截断，避免一次请求烧掉大量 token
        return m.length() > 200 ? m.substring(0, 200) : m;
    }

    private String newId()
    {
        return UUID.randomUUID().toString().replace("-", "");
    }

    private boolean isBlank(String s)
    {
        return s == null || s.trim().isEmpty();
    }

    private String nvl(String s)
    {
        return s == null ? "" : s;
    }
}
