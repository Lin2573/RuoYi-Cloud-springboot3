package com.ruoyi.system.hotel.mapper;

import java.util.List;
import java.util.Map;
import com.ruoyi.system.hotel.domain.HotelReview;

/**
 * 住客评价 Mapper
 */
public interface HotelReviewMapper
{
    int insertReview(HotelReview review);

    HotelReview selectReviewById(Long reviewId);

    HotelReview selectReviewByCheckinId(Long checkinId);

    List<HotelReview> selectReviewList(HotelReview query);

    List<HotelReview> selectByUserId(Long userId);

    /** 管理员回复评价 */
    int updateReply(HotelReview review);

    /** 总评分：count / avgScore */
    Map<String, Object> selectReviewSummary();
}
