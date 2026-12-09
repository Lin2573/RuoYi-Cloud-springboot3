package com.ruoyi.system.hotel.service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.ruoyi.common.core.exception.ServiceException;
import com.ruoyi.common.core.utils.StringUtils;
import com.ruoyi.system.hotel.domain.HotelCheckin;
import com.ruoyi.system.hotel.domain.HotelGuest;
import com.ruoyi.system.hotel.domain.HotelReview;
import com.ruoyi.system.hotel.mapper.HotelCheckinMapper;
import com.ruoyi.system.hotel.mapper.HotelGuestMapper;
import com.ruoyi.system.hotel.mapper.HotelReviewMapper;

/**
 * 住客评价（五星评分 + 文字评论）
 */
@Service
public class HotelReviewService
{
    @Autowired
    private HotelReviewMapper reviewMapper;

    @Autowired
    private HotelCheckinMapper checkinMapper;

    @Autowired
    private HotelGuestMapper guestMapper;

    /** 退房后提交评分与评论 */
    @Transactional(rollbackFor = Exception.class)
    public HotelReview submit(Long userId, HotelReview form)
    {
        if (form.getCheckinId() == null)
        {
            throw new ServiceException("入住记录不能为空");
        }
        HotelCheckin checkin = checkinMapper.selectCheckinById(form.getCheckinId());
        if (checkin == null)
        {
            throw new ServiceException("入住记录不存在");
        }
        if (!isOwner(checkin, userId))
        {
            throw new ServiceException("无权评价该入住记录");
        }
        if (!"1".equals(checkin.getStatus()))
        {
            throw new ServiceException("退房后才能评价");
        }
        if (reviewMapper.selectReviewByCheckinId(checkin.getCheckinId()) != null)
        {
            throw new ServiceException("该次入住已评价，感谢你的反馈");
        }
        if (form.getScore() == null || form.getScore() < 1 || form.getScore() > 5)
        {
            throw new ServiceException("请选择 1-5 星评分");
        }
        String content = StringUtils.isBlank(form.getContent()) ? "" : form.getContent().trim();
        if (content.length() > 500)
        {
            throw new ServiceException("评论内容不能超过 500 字");
        }

        HotelReview review = new HotelReview();
        review.setCheckinId(checkin.getCheckinId());
        review.setOrderId(checkin.getOrderId());
        review.setUserId(userId);
        review.setTypeId(checkin.getTypeId());
        review.setScore(form.getScore());
        review.setContent(content);
        // 需求：住客评价匿名展示
        review.setAnonymous("1");
        reviewMapper.insertReview(review);
        return reviewMapper.selectReviewByCheckinId(checkin.getCheckinId());
    }

    /** 查看某次入住的评价 */
    public HotelReview selectMyReview(Long checkinId, Long userId)
    {
        HotelCheckin checkin = checkinMapper.selectCheckinById(checkinId);
        if (checkin == null)
        {
            return null;
        }
        if (!isOwner(checkin, userId))
        {
            throw new ServiceException("无权查看该评价");
        }
        return reviewMapper.selectReviewByCheckinId(checkinId);
    }

    public List<HotelReview> selectList(HotelReview query)
    {
        return reviewMapper.selectReviewList(query);
    }

    /** 住客：我的全部评价（用于个人中心判断哪次入住已评价） */
    public List<HotelReview> selectMyReviews(Long userId)
    {
        return reviewMapper.selectByUserId(userId);
    }

    /** 管理员回复住客评价（可覆盖更新） */
    @Transactional(rollbackFor = Exception.class)
    public HotelReview reply(Long reviewId, String content, String operator)
    {
        if (reviewId == null)
        {
            throw new ServiceException("评价不能为空");
        }
        if (StringUtils.isBlank(content))
        {
            throw new ServiceException("回复内容不能为空");
        }
        String replyContent = content.trim();
        if (replyContent.length() > 500)
        {
            throw new ServiceException("回复内容不能超过 500 字");
        }
        if (reviewMapper.selectReviewById(reviewId) == null)
        {
            throw new ServiceException("评价不存在");
        }
        HotelReview update = new HotelReview();
        update.setReviewId(reviewId);
        update.setReplyContent(replyContent);
        update.setReplyBy(operator);
        reviewMapper.updateReply(update);
        return reviewMapper.selectReviewById(reviewId);
    }

    /** 总评分（所有住客评分的平均值） */
    public Map<String, Object> summary()
    {
        Map<String, Object> row = reviewMapper.selectReviewSummary();
        Map<String, Object> data = new HashMap<>();
        data.put("total", row == null || row.get("total") == null ? 0 : row.get("total"));
        data.put("avgScore", row == null || row.get("avgScore") == null ? 0 : row.get("avgScore"));
        return data;
    }

    private boolean isOwner(HotelCheckin checkin, Long userId)
    {
        if (checkin.getGuestId() == null)
        {
            return false;
        }
        HotelGuest guest = guestMapper.selectGuestById(checkin.getGuestId());
        return guest != null && userId != null && userId.equals(guest.getUserId());
    }
}
