package com.ruoyi.system.hotel.domain;

import com.ruoyi.common.core.web.domain.BaseEntity;

/**
 * 酒店政策问答对象 hotel_faq
 *
 * <p>住客助手的 RAG 知识库素材来源：退改规则、押金、早餐、停车、加床、
 * 入住/退房时间等对外可公开的政策说明。</p>
 */
public class HotelFaq extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    private Long faqId;

    /** 分类：checkin 入住退房 / service 服务设施 / policy 政策规则 / payment 支付发票 */
    private String category;

    /** 标准问题 */
    private String question;

    /** 标准答案 */
    private String answer;

    /** 检索关键词，逗号分隔 */
    private String keywords;

    /** 排序，越小越靠前 */
    private Integer sort;

    /** 状态：0上架 1下架 */
    private String status;

    private String delFlag;

    public Long getFaqId() { return faqId; }
    public void setFaqId(Long faqId) { this.faqId = faqId; }
    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }
    public String getQuestion() { return question; }
    public void setQuestion(String question) { this.question = question; }
    public String getAnswer() { return answer; }
    public void setAnswer(String answer) { this.answer = answer; }
    public String getKeywords() { return keywords; }
    public void setKeywords(String keywords) { this.keywords = keywords; }
    public Integer getSort() { return sort; }
    public void setSort(Integer sort) { this.sort = sort; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getDelFlag() { return delFlag; }
    public void setDelFlag(String delFlag) { this.delFlag = delFlag; }
}