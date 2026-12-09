package com.ruoyi.system.hotel.assistant.domain;

import java.util.List;

/**
 * 对话回复
 */
public class AssistantReplyVo
{
    private String sessionId;

    /** 回复正文 */
    private String answer;

    /** 回答来源：rule 规则直答 / cache 缓存命中 / ai 模型生成 / fallback 降级 */
    private String source;

    /** 本次调用的工具名，前端可用于展示“已查询房态”等提示 */
    private List<String> tools;

    public AssistantReplyVo() { }

    public AssistantReplyVo(String sessionId, String answer, String source, List<String> tools)
    {
        this.sessionId = sessionId;
        this.answer = answer;
        this.source = source;
        this.tools = tools;
    }

    public String getSessionId() { return sessionId; }
    public void setSessionId(String sessionId) { this.sessionId = sessionId; }
    public String getAnswer() { return answer; }
    public void setAnswer(String answer) { this.answer = answer; }
    public String getSource() { return source; }
    public void setSource(String source) { this.source = source; }
    public List<String> getTools() { return tools; }
    public void setTools(List<String> tools) { this.tools = tools; }

    private List<java.util.Map<String, Object>> rooms;
    public List<java.util.Map<String, Object>> getRooms() { return rooms; }
    public void setRooms(List<java.util.Map<String, Object>> rooms) { this.rooms = rooms; }
}
