package com.ruoyi.system.hotel.service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONObject;
import com.ruoyi.common.redis.service.RedisService;
import com.ruoyi.system.hotel.assistant.config.HotelAiProperties;
import com.ruoyi.system.hotel.assistant.service.DeepSeekClient;
import com.ruoyi.system.hotel.domain.HotelReview;
import com.ruoyi.system.hotel.util.HotelUtils;

/**
 * 住客评价 AI 摘要
 *
 * <p>把最近若干条带文字的评论压成一段不超过 100 字的口碑概括，展示在评论区顶部。</p>
 *
 * <p>“动态”来自缓存键：键里带最新评价 ID 和评价总数，只要有新评价入库，键就变了，
 * 下次访问自然重新生成，不需要定时任务，也不需要手动清缓存。没有新评价时一天最多生成几次，
 * 单次约 300 token，成本可以忽略。</p>
 */
@Service
public class HotelReviewDigestService
{
    private static final Logger log = LoggerFactory.getLogger(HotelReviewDigestService.class);

    /** 参与总结的评论条数上限，越多越准也越贵，20 条足够看出趋势 */
    private static final int SAMPLE_SIZE = 20;

    /** 先取最近多少条，剩下的名额留给低分评论 */
    private static final int RECENT_SIZE = 14;

    /** 单条评论截断长度，防止一条长评挤掉其他样本 */
    private static final int COMMENT_MAX = 60;

    private static final String CACHE_PREFIX = "hotel:review:digest:v1:";

    private static final long CACHE_HOURS = 6L;

    private static final int MAX_TOKENS = 220;

    private static final double TEMPERATURE = 0.4;

    private static final String SYSTEM = "你是酒店点评分析助手。根据给定的评分统计和评论片段，用一段不超过100字的中文概括酒店当前口碑："
            + "先给整体倾向，再说1-2个亮点，最后说1个最需要改进的点；只依据给定内容，不编造；"
            + "不要逐条复述评论；不要出现姓名、手机号或房间号。";

    @Autowired
    private HotelReviewService reviewService;

    @Autowired
    private DeepSeekClient aiClient;

    @Autowired
    private HotelAiProperties props;

    @Autowired
    private RedisService redisService;

    /**
     * 获取口碑摘要
     *
     * @param force 是否跳过缓存强制重新生成（管理员用）
     */
    public Map<String, Object> digest(boolean force)
    {
        List<HotelReview> all = loadAll();

        if (all.isEmpty())
        {
            Map<String, Object> empty = new LinkedHashMap<>();
            empty.put("summary", "酒店还没有住客评价，欢迎成为第一位分享入住体验的住客。");
            empty.put("total", 0);
            empty.put("avgScore", "0.0");
            empty.put("distribution", new LinkedHashMap<String, Integer>());
            empty.put("updatedAt", now());
            empty.put("source", "empty");
            return empty;
        }

        String cacheKey = cacheKey(all);
        if (!force)
        {
            Map<String, Object> cached = readCache(cacheKey);
            if (cached != null)
            {
                cached.put("source", "cache");
                return cached;
            }
        }

        Stats stats = stats(all);
        String summary = null;
        String source = "fallback";

        if (aiClient.available() && !aiClient.overBudget())
        {
            try
            {
                String text = aiClient.chatText(props.getModel(), buildMessages(stats, all), MAX_TOKENS, TEMPERATURE);
                if (text != null && !text.trim().isEmpty())
                {
                    summary = text.replace("\n", " ").replaceAll("\\s+", " ").trim();
                    source = "ai";
                }
            }
            catch (Exception e)
            {
                log.warn("生成点评摘要失败，改用模板：{}", e.getMessage());
            }
        }

        if (summary == null)
        {
            summary = template(stats);
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("summary", summary);
        result.put("total", stats.total);
        result.put("avgScore", fmt(stats.avg));
        result.put("distribution", stats.distribution());
        result.put("updatedAt", now());
        result.put("source", source);

        writeCache(cacheKey, result);
        return result;
    }

    // ------------------------------------------------------------------ 数据与提示词

    private List<HotelReview> loadAll()
    {
        try
        {
            List<HotelReview> list = reviewService.selectList(new HotelReview());
            return list == null ? new ArrayList<HotelReview>() : list;
        }
        catch (Exception e)
        {
            log.warn("读取评价列表失败：{}", e.getMessage());
            return new ArrayList<>();
        }
    }

    private List<JSONObject> buildMessages(Stats stats, List<HotelReview> all)
    {
        StringBuilder sb = new StringBuilder();
        sb.append("统计：共").append(stats.total).append("条评价，均分").append(fmt(stats.avg)).append("；分布 ");
        sb.append("5星").append(stats.dist[0]).append("条、")
                .append("4星").append(stats.dist[1]).append("条、")
                .append("3星").append(stats.dist[2]).append("条、")
                .append("2星").append(stats.dist[3]).append("条、")
                .append("1星").append(stats.dist[4]).append("条。");
        sb.append("\n评论片段：\n");

        List<HotelReview> sample = pickSample(all);
        if (sample.isEmpty())
        {
            sb.append("（暂无文字评论，只有评分）\n");
        }
        else
        {
            for (HotelReview r : sample)
            {
                sb.append("[").append(r.getScore() == null ? "-" : r.getScore()).append("] ")
                        .append(clean(r.getContent())).append("\n");
            }
        }

        List<JSONObject> messages = new ArrayList<>();
        messages.add(msg("system", SYSTEM));
        messages.add(msg("user", sb.toString().trim()));
        return messages;
    }

    /**
     * 取样：最近 14 条 + 最多 6 条低分评论，避免只总结到一片好评
     */
    private List<HotelReview> pickSample(List<HotelReview> all)
    {
        List<HotelReview> withText = new ArrayList<>();
        for (HotelReview r : all)
        {
            if (r.getContent() != null && !r.getContent().trim().isEmpty())
            {
                withText.add(r);
            }
        }

        List<HotelReview> sample = new ArrayList<>();
        for (HotelReview r : withText)
        {
            if (sample.size() >= RECENT_SIZE)
            {
                break;
            }
            sample.add(r);
        }
        for (HotelReview r : withText)
        {
            if (sample.size() >= SAMPLE_SIZE)
            {
                break;
            }
            if (r.getScore() != null && r.getScore() <= 2 && !sample.contains(r))
            {
                sample.add(r);
            }
        }
        for (HotelReview r : withText)
        {
            if (sample.size() >= SAMPLE_SIZE)
            {
                break;
            }
            if (!sample.contains(r))
            {
                sample.add(r);
            }
        }
        return sample;
    }

    /** 去掉换行、手机号、房号，避免把隐私喂给模型 */
    private String clean(String s)
    {
        if (s == null)
        {
            return "";
        }
        String t = s.replaceAll("\\s+", " ").trim();
        t = t.replaceAll("1[3-9]\\d{9}", "***");
        t = t.replaceAll("\\d{3,4}号?房", "某房");
        return t.length() <= COMMENT_MAX ? t : t.substring(0, COMMENT_MAX);
    }

    /** 模型不可用时的兜底文案，保证卡片永远有内容 */
    private String template(Stats stats)
    {
        String trend;
        if (stats.avg >= 4.5)
        {
            trend = "整体口碑很好";
        }
        else if (stats.avg >= 4.0)
        {
            trend = "整体口碑良好";
        }
        else if (stats.avg >= 3.5)
        {
            trend = "整体口碑中等，仍有提升空间";
        }
        else
        {
            trend = "口碑偏弱，建议重点关注住客反馈";
        }
        int low = stats.dist[3] + stats.dist[4];
        return "共" + stats.total + "条评价，均分" + fmt(stats.avg) + "，" + trend
                + "。其中5星" + stats.dist[0] + "条、4星" + stats.dist[1] + "条，1-2星" + low + "条。";
    }

    // ------------------------------------------------------------------ 统计

    private Stats stats(List<HotelReview> all)
    {
        Stats s = new Stats();
        s.total = all.size();
        long sum = 0;
        for (HotelReview r : all)
        {
            int score = r.getScore() == null ? 0 : r.getScore();
            if (score >= 1 && score <= 5)
            {
                s.dist[5 - score]++;
            }
            sum += score;
        }
        s.avg = s.total == 0 ? 0D : (double) sum / s.total;
        return s;
    }

    /** 内部统计结构 */
    private static class Stats
    {
        int total;

        double avg;

        /** 下标 0=5星 … 4=1星 */
        int[] dist = new int[5];

        Map<String, Integer> distribution()
        {
            Map<String, Integer> m = new LinkedHashMap<>();
            m.put("5", dist[0]);
            m.put("4", dist[1]);
            m.put("3", dist[2]);
            m.put("2", dist[3]);
            m.put("1", dist[4]);
            return m;
        }
    }

    // ------------------------------------------------------------------ 缓存

    private String cacheKey(List<HotelReview> all)
    {
        Long latestId = all.get(0).getReviewId();
        return CACHE_PREFIX + (latestId == null ? 0L : latestId) + ":" + all.size();
    }

    private Map<String, Object> readCache(String key)
    {
        try
        {
            String json = redisService.getCacheObject(key);
            if (json == null || json.trim().isEmpty())
            {
                return null;
            }
            JSONObject obj = JSON.parseObject(json);
            return obj == null ? null : new LinkedHashMap<>(obj);
        }
        catch (Exception e)
        {
            log.debug("读取摘要缓存失败：{}", e.getMessage());
            return null;
        }
    }

    private void writeCache(String key, Map<String, Object> value)
    {
        try
        {
            redisService.setCacheObject(key, JSON.toJSONString(value), CACHE_HOURS, TimeUnit.HOURS);
        }
        catch (Exception e)
        {
            log.debug("写入摘要缓存失败：{}", e.getMessage());
        }
    }

    // ------------------------------------------------------------------ 小工具

    private JSONObject msg(String role, String content)
    {
        JSONObject o = new JSONObject();
        o.put("role", role);
        o.put("content", content);
        return o;
    }

    private String fmt(double v)
    {
        return String.format("%.1f", v);
    }

    private String now()
    {
        return LocalDateTime.now().format(HotelUtils.TIME_FMT);
    }
}