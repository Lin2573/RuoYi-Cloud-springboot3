package com.ruoyi.system.hotel.assistant.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 智能助手（DeepSeek）配置，Nacos 中 hotel.ai.* 可覆盖
 *
 * <p>省钱相关参数集中在这里：max-tokens 控制输出、history-limit 控制历史长度、
 * answer-cache-seconds 控制答案缓存、daily-token-budget 控制日预算。</p>
 */
@Component
@ConfigurationProperties(prefix = "hotel.ai")
public class HotelAiProperties
{
    /** 总开关，关闭后所有请求走规则兜底 */
    private boolean enabled = true;

    /** 接口地址（OpenAI 兼容格式，末尾不带 /） */
    private String baseUrl = "https://api.deepseek.com/v1";

    /** API Key，建议通过环境变量 HOTEL_AI_API_KEY 注入，不要写死在代码里 */
    private String apiKey = "";

    /** 住客/前台使用的模型 */
    private String model = "deepseek-chat";

    /** 管理员经营分析使用的模型，可换更强的版本 */
    private String modelAdmin = "deepseek-chat";

    /** 单次回复最大 token（省钱关键项，别留大值） */
    private int maxTokens = 400;

    /** 温度，越低越少废话 */
    private double temperature = 0.3;

    /** 请求超时（秒） */
    private int timeoutSeconds = 40;

    /** 保留的历史消息条数（user+assistant 合计） */
    private int historyLimit = 6;

    /** 工具调用最大轮数，超过后强制收口 */
    private int maxToolRounds = 2;

    /** 答案缓存秒数（同角色+同用户+同问题直接复用） */
    private int answerCacheSeconds = 60;

    /** 会话保留分钟数 */
    private int sessionTimeoutMinutes = 30;

    /** 每日 token 预算，0 表示不限制 */
    private long dailyTokenBudget = 0;

    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }
    public String getBaseUrl() { return baseUrl; }
    public void setBaseUrl(String baseUrl) { this.baseUrl = baseUrl; }
    public String getApiKey() { return apiKey; }
    public void setApiKey(String apiKey) { this.apiKey = apiKey; }
    public String getModel() { return model; }
    public void setModel(String model) { this.model = model; }
    public String getModelAdmin() { return modelAdmin; }
    public void setModelAdmin(String modelAdmin) { this.modelAdmin = modelAdmin; }
    public int getMaxTokens() { return maxTokens; }
    public void setMaxTokens(int maxTokens) { this.maxTokens = maxTokens; }
    public double getTemperature() { return temperature; }
    public void setTemperature(double temperature) { this.temperature = temperature; }
    public int getTimeoutSeconds() { return timeoutSeconds; }
    public void setTimeoutSeconds(int timeoutSeconds) { this.timeoutSeconds = timeoutSeconds; }
    public int getHistoryLimit() { return historyLimit; }
    public void setHistoryLimit(int historyLimit) { this.historyLimit = historyLimit; }
    public int getMaxToolRounds() { return maxToolRounds; }
    public void setMaxToolRounds(int maxToolRounds) { this.maxToolRounds = maxToolRounds; }
    public int getAnswerCacheSeconds() { return answerCacheSeconds; }
    public void setAnswerCacheSeconds(int answerCacheSeconds) { this.answerCacheSeconds = answerCacheSeconds; }
    public int getSessionTimeoutMinutes() { return sessionTimeoutMinutes; }
    public void setSessionTimeoutMinutes(int sessionTimeoutMinutes) { this.sessionTimeoutMinutes = sessionTimeoutMinutes; }
    public long getDailyTokenBudget() { return dailyTokenBudget; }
    public void setDailyTokenBudget(long dailyTokenBudget) { this.dailyTokenBudget = dailyTokenBudget; }

    /** API Key 是否已配置 */
    public boolean configured()
    {
        return apiKey != null && !apiKey.trim().isEmpty();
    }
}