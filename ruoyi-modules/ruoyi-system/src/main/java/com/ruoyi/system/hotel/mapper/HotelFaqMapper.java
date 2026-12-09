package com.ruoyi.system.hotel.mapper;

import java.util.List;
import com.ruoyi.system.hotel.domain.HotelFaq;

/**
 * 酒店政策问答 Mapper
 */
public interface HotelFaqMapper
{
    /** 列表查询（可按分类、关键词、状态筛选） */
    List<HotelFaq> selectFaqList(HotelFaq query);

    HotelFaq selectFaqById(Long faqId);

    int insertFaq(HotelFaq faq);

    int updateFaq(HotelFaq faq);

    int deleteFaqByIds(Long[] faqIds);
}