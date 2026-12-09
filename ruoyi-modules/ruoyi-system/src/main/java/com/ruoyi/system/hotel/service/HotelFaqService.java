package com.ruoyi.system.hotel.service;

import java.util.List;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import com.ruoyi.common.core.exception.ServiceException;
import com.ruoyi.common.core.utils.StringUtils;
import com.ruoyi.system.hotel.domain.HotelFaq;
import com.ruoyi.system.hotel.mapper.HotelFaqMapper;

/**
 * 酒店政策问答（住客助手知识库素材）
 */
@Service
public class HotelFaqService
{
    @Autowired
    private HotelFaqMapper faqMapper;

    /** 住客端：只返回上架问答 */
    public List<HotelFaq> selectPublicList(HotelFaq query)
    {
        HotelFaq condition = query == null ? new HotelFaq() : query;
        condition.setStatus("0");
        return faqMapper.selectFaqList(condition);
    }

    /**
     * 关键词检索（问题 / 关键词 / 答案 三处模糊匹配，只查上架内容）。
     *
     * <p>复用了 {@code question} 字段承载检索词，Mapper 里已做三列 OR 匹配。</p>
     */
    public List<HotelFaq> search(String keyword)
    {
        HotelFaq query = new HotelFaq();
        query.setStatus("0");
        query.setQuestion(StringUtils.isBlank(keyword) ? null : keyword.trim());
        return faqMapper.selectFaqList(query);
    }

    /** 管理端：全部问答（含下架） */
    public List<HotelFaq> selectList(HotelFaq query)
    {
        return faqMapper.selectFaqList(query);
    }

    public HotelFaq selectById(Long faqId)
    {
        return faqMapper.selectFaqById(faqId);
    }

    public int insert(HotelFaq faq)
    {
        validate(faq);
        if (faq.getStatus() == null)
        {
            faq.setStatus("0");
        }
        if (faq.getSort() == null)
        {
            faq.setSort(0);
        }
        return faqMapper.insertFaq(faq);
    }

    public int update(HotelFaq faq)
    {
        if (faq.getFaqId() == null)
        {
            throw new ServiceException("问答 ID 不能为空");
        }
        validate(faq);
        return faqMapper.updateFaq(faq);
    }

    public int delete(Long[] faqIds)
    {
        if (faqIds == null || faqIds.length == 0)
        {
            throw new ServiceException("请选择要删除的问答");
        }
        return faqMapper.deleteFaqByIds(faqIds);
    }

    private void validate(HotelFaq faq)
    {
        if (StringUtils.isBlank(faq.getQuestion()))
        {
            throw new ServiceException("问题不能为空");
        }
        if (StringUtils.isBlank(faq.getAnswer()))
        {
            throw new ServiceException("答案不能为空");
        }
        if (faq.getQuestion().trim().length() > 200)
        {
            throw new ServiceException("问题不能超过 200 字");
        }
        if (faq.getAnswer().trim().length() > 2000)
        {
            throw new ServiceException("答案不能超过 2000 字");
        }
    }
}