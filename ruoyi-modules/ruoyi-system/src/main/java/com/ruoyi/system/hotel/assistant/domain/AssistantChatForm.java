package com.ruoyi.system.hotel.assistant.domain;

/**
 * 对话请求体
 */
public class AssistantChatForm
{
    /** 会话 ID，首次为空，后端生成后返回 */
    private String sessionId;

    /** 用户问题 */
    private String message;

    public String getSessionId() { return sessionId; }
    public void setSessionId(String sessionId) { this.sessionId = sessionId; }
    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }
}