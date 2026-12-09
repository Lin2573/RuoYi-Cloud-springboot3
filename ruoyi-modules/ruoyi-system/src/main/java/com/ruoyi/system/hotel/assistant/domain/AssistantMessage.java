package com.ruoyi.system.hotel.assistant.domain;

/**
 * 会话中的一条消息（只存 user / assistant 的纯文本）
 *
 * <p>工具调用的原始 JSON 不落历史，避免每轮重复计费。</p>
 */
public class AssistantMessage
{
    private String role;
    private String content;

    public AssistantMessage() { }

    public AssistantMessage(String role, String content)
    {
        this.role = role;
        this.content = content;
    }

    public String getRole() { return role; }
    public void setRole(String role) { this.role = role; }
    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }
}