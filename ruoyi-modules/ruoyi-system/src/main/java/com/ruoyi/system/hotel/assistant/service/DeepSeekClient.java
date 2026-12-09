package com.ruoyi.system.hotel.assistant.service;

import java.io.IOException;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.util.function.Consumer;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.TimeUnit;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONArray;
import com.alibaba.fastjson2.JSONObject;
import com.ruoyi.common.core.exception.ServiceException;
import com.ruoyi.common.redis.service.RedisService;
import com.ruoyi.system.hotel.assistant.config.HotelAiProperties;
import com.ruoyi.system.hotel.util.HotelUtils;

/**
 * DeepSeek 调用客户端（OpenAI 兼容协议）
 *
 * <p>智能助手、点评摘要等所有 AI 功能共用这一个入口，好处是：HTTP、错误处理、token 计量、
 * 日预算都只有一份实现，不会各写一套然后慢慢跑偏。</p>
 */
@Component
public class DeepSeekClient
{
    private static final Logger log = LoggerFactory.getLogger(DeepSeekClient.class);

    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .version(HttpClient.Version.HTTP_1_1)
            .build();

    @Autowired
    private HotelAiProperties props;

    @Autowired
    private RedisService redisService;

    /** 是否已开启且配置了 Key */
    public boolean available()
    {
        return props.isEnabled() && props.configured();
    }

    /**
     * 发起一次对话补全请求
     *
     * @param model       模型名
     * @param messages    消息体
     * @param tools       工具定义，可为 null
     * @param maxTokens   本次最大输出
     * @param temperature 温度
     * @return 原始响应 JSON（含 choices / usage）
     */
    public JSONObject chat(String model, List<JSONObject> messages, JSONArray tools, int maxTokens, double temperature)
    {
        return chat(model, messages, tools, maxTokens, temperature, null);
    }

    public JSONObject chat(String model, List<JSONObject> messages, JSONArray tools, int maxTokens,
            double temperature, Consumer<String> output)
    {
        JSONObject body = new JSONObject();
        body.put("model", model);
        body.put("messages", messages);
        body.put("temperature", temperature);
        body.put("max_tokens", maxTokens);
        body.put("stream", output != null);
        if (output != null)
        {
            body.put("stream_options", JSONObject.of("include_usage", true));
        }
        if (tools != null && !tools.isEmpty())
        {
            body.put("tools", tools);
            body.put("tool_choice", "auto");
        }

        HttpRequest request = HttpRequest.newBuilder(URI.create(endpoint()))
                .timeout(Duration.ofSeconds(props.getTimeoutSeconds()))
                .header("Content-Type", "application/json; charset=utf-8")
                .header("Authorization", "Bearer " + props.getApiKey().trim())
                .POST(HttpRequest.BodyPublishers.ofString(body.toJSONString(), StandardCharsets.UTF_8))
                .build();

        HttpResponse<String> response;
        try
        {
            if (output != null)
            {
                return readStream(request, output);
            }
            response = httpClient.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        }
        catch (HttpTimeoutException e)
        {
            throw new ServiceException("模型响应超时");
        }
        catch (InterruptedException e)
        {
            Thread.currentThread().interrupt();
            throw new ServiceException("模型调用被中断");
        }
        catch (IOException e)
        {
            log.warn("调用 DeepSeek 网络异常：{}", e.getMessage());
            throw new ServiceException("网络异常，模型暂时不可用");
        }

        if (response.statusCode() != 200)
        {
            log.warn("DeepSeek 返回 HTTP {}：{}", response.statusCode(), abbreviate(response.body(), 200));
            if (response.statusCode() == 401)
            {
                throw new ServiceException("API Key 无效或已过期");
            }
            if (response.statusCode() == 402)
            {
                throw new ServiceException("账户余额不足");
            }
            if (response.statusCode() == 429)
            {
                throw new ServiceException("调用过于频繁，请稍后再试");
            }
            throw new ServiceException("模型服务异常（" + response.statusCode() + "）");
        }

        JSONObject json;
        try
        {
            json = JSON.parseObject(response.body());
        }
        catch (Exception e)
        {
            throw new ServiceException("模型返回内容无法解析");
        }
        if (json == null)
        {
            throw new ServiceException("模型返回为空");
        }
        JSONObject error = json.getJSONObject("error");
        if (error != null)
        {
            throw new ServiceException("模型调用失败：" + abbreviate(error.getString("message"), 40));
        }
        recordUsage(json.getJSONObject("usage"));
        return json;
    }

    /**
     * 取纯文本回答（不涉及工具调用），返回内容可能为空字符串
     */
    public String chatText(String model, List<JSONObject> messages, int maxTokens, double temperature)
    {
        JSONObject resp = chat(model, messages, null, maxTokens, temperature);
        JSONObject choice = firstChoice(resp);
        if (choice == null)
        {
            return "";
        }
        JSONObject message = choice.getJSONObject("message");
        return message == null || message.getString("content") == null ? "" : message.getString("content").trim();
    }

    /** 取 choices[0]，保留 finish_reason 用于判断是否被 max_tokens 截断 */
    public JSONObject firstChoice(JSONObject resp)
    {
        JSONArray choices = resp == null ? null : resp.getJSONArray("choices");
        if (choices == null || choices.isEmpty())
        {
            return null;
        }
        return choices.getJSONObject(0);
    }

    /** 今日已用 token，Redis 里没有记录时返回 0 */
    public long todayTokens()
    {
        Long used = safeGet(usageKey());
        return used == null ? 0L : used;
    }

    public long dailyBudget()
    {
        return props.getDailyTokenBudget();
    }

    /** 是否超出日预算 */
    public boolean overBudget()
    {
        if (props.getDailyTokenBudget() <= 0)
        {
            return false;
        }
        return todayTokens() >= props.getDailyTokenBudget();
    }

    private JSONObject readStream(HttpRequest request, Consumer<String> output) throws IOException, InterruptedException
    {
        var response = httpClient.send(request, HttpResponse.BodyHandlers.ofInputStream());
        try (var reader = new BufferedReader(new InputStreamReader(response.body(), StandardCharsets.UTF_8)))
        {
            if (response.statusCode() != 200)
            {
                throw new ServiceException("模型服务异常（" + response.statusCode() + "）");
            }
            StringBuilder text = new StringBuilder();
            JSONArray tools = new JSONArray();
            String finish = null;
            String line;
            while ((line = reader.readLine()) != null)
            {
                if (!line.startsWith("data:")) continue;
                String payload = line.substring(5).trim();
                if ("[DONE]".equals(payload)) break;
                if (payload.isEmpty()) continue;
                JSONObject chunk = JSON.parseObject(payload);
                if (chunk.containsKey("error")) throw new ServiceException("模型响应中断");
                if (chunk.getJSONObject("usage") != null) recordUsage(chunk.getJSONObject("usage"));
                JSONObject choice = firstChoice(chunk);
                if (choice == null) continue;
                if (choice.getString("finish_reason") != null) finish = choice.getString("finish_reason");
                JSONObject delta = choice.getJSONObject("delta");
                if (delta == null) continue;
                String token = delta.getString("content");
                if (token != null && !token.isEmpty())
                {
                    text.append(token);
                    output.accept(token);
                }
                JSONArray calls = delta.getJSONArray("tool_calls");
                if (calls == null) continue;
                for (int i = 0; i < calls.size(); i++)
                {
                    JSONObject part = calls.getJSONObject(i);
                    int index = part.getIntValue("index");
                    if (index == tools.size())
                    {
                        tools.add(JSONObject.of("type", "function", "function", JSONObject.of("arguments", "")));
                    }
                    JSONObject call = tools.getJSONObject(index);
                    if (part.getString("id") != null) call.put("id", part.getString("id"));
                    JSONObject fn = part.getJSONObject("function");
                    if (fn == null) continue;
                    JSONObject target = call.getJSONObject("function");
                    if (fn.getString("name") != null) target.put("name", fn.getString("name"));
                    if (fn.getString("arguments") != null)
                    {
                        target.put("arguments", target.getString("arguments") + fn.getString("arguments"));
                    }
                }
            }
            if (finish == null) throw new ServiceException("模型响应中断，请重试");
            JSONObject message = JSONObject.of("content", text.toString(), "tool_calls", tools);
            return JSONObject.of("choices", JSONArray.of(JSONObject.of("message", message, "finish_reason", finish)));
        }
    }

    private String endpoint()
    {
        String base = props.getBaseUrl() == null ? "" : props.getBaseUrl().trim();
        while (base.endsWith("/"))
        {
            base = base.substring(0, base.length() - 1);
        }
        if (base.isEmpty())
        {
            base = "https://api.deepseek.com/v1";
        }
        return base + "/chat/completions";
    }

    private String usageKey()
    {
        return "hotel:ai:usage:" + LocalDate.now().format(HotelUtils.DATE_FMT);
    }

    private void recordUsage(JSONObject usage)
    {
        if (usage == null)
        {
            return;
        }
        int prompt = usage.getIntValue("prompt_tokens", 0);
        int completion = usage.getIntValue("completion_tokens", 0);
        long total = (long) prompt + completion;
        if (total <= 0)
        {
            return;
        }
        try
        {
            Long cur = safeGet(usageKey());
            redisService.setCacheObject(usageKey(), (cur == null ? 0L : cur) + total, 2L, TimeUnit.DAYS);
        }
        catch (Exception e)
        {
            log.debug("记录 token 用量失败：{}", e.getMessage());
        }
        log.info("hotel-ai tokens prompt={} completion={} total={}", prompt, completion, total);
    }

    private Long safeGet(String key)
    {
        try
        {
            Object v = redisService.getCacheObject(key);
            if (v == null)
            {
                return null;
            }
            if (v instanceof Number)
            {
                return ((Number) v).longValue();
            }
            return Long.parseLong(String.valueOf(v));
        }
        catch (Exception e)
        {
            return null;
        }
    }

    private String abbreviate(String s, int max)
    {
        if (s == null)
        {
            return "";
        }
        String t = s.replace("\n", " ");
        return t.length() <= max ? t : t.substring(0, max) + "...";
    }
}
