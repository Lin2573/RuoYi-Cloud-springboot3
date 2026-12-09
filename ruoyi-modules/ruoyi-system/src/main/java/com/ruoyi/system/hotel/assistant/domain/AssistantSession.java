package com.ruoyi.system.hotel.assistant.domain;

import java.util.ArrayList;
import java.util.List;

/**
 * 会话状态：历史 + 槽位
 *
 * <p>槽位（入住/离店日期、房型）单独存，用户说“那再加一晚”时直接改槽位，
 * 不用让模型重新解析整段历史。</p>
 */
public class AssistantSession
{
    private String sessionId;

    /** guest / reception / admin */
    private String role;

    /** 槽位：入住日期 yyyy-MM-dd */
    private String checkInDate;

    /** 槽位：离店日期 yyyy-MM-dd */
    private String checkOutDate;

    /** 槽位：房型 ID */
    private Long typeId;

    /** 槽位：房型名称 */
    private String typeName;

    /** 最近若干条对话（只存结论，不存工具原始返回） */
    private List<AssistantMessage> history = new ArrayList<>();

    private Long updateTime;

    public String getSessionId() { return sessionId; }
    public void setSessionId(String sessionId) { this.sessionId = sessionId; }
    public String getRole() { return role; }
    public void setRole(String role) { this.role = role; }
    public String getCheckInDate() { return checkInDate; }
    public void setCheckInDate(String checkInDate) { this.checkInDate = checkInDate; }
    public String getCheckOutDate() { return checkOutDate; }
    public void setCheckOutDate(String checkOutDate) { this.checkOutDate = checkOutDate; }
    public Long getTypeId() { return typeId; }
    public void setTypeId(Long typeId) { this.typeId = typeId; }
    public String getTypeName() { return typeName; }
    public void setTypeName(String typeName) { this.typeName = typeName; }
    public List<AssistantMessage> getHistory() { return history; }
    public void setHistory(List<AssistantMessage> history) { this.history = history; }
    public Long getUpdateTime() { return updateTime; }
    public void setUpdateTime(Long updateTime) { this.updateTime = updateTime; }

    private Integer guests;
    private Integer budget;
    private String bedType;

    public Integer getGuests() { return guests; }
    public void setGuests(Integer guests) { this.guests = guests; }
    public Integer getBudget() { return budget; }
    public void setBudget(Integer budget) { this.budget = budget; }
    public String getBedType() { return bedType; }
    public void setBedType(String bedType) { this.bedType = bedType; }
}
