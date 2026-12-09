package com.ruoyi.system.hotel.controller;

import java.util.List;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import com.ruoyi.common.core.web.controller.BaseController;
import com.ruoyi.common.core.web.domain.AjaxResult;
import com.ruoyi.common.core.web.page.TableDataInfo;
import com.ruoyi.common.security.annotation.RequiresPermissions;
import com.ruoyi.common.security.utils.SecurityUtils;
import com.ruoyi.system.hotel.domain.HotelReview;
import com.ruoyi.system.hotel.service.HotelReviewDigestService;
import com.ruoyi.system.hotel.service.HotelReviewService;

/**
 * 住客评价（评分 + 匿名评论）
 */
@RestController
@RequestMapping("/hotel/review")
public class HotelReviewController extends BaseController
{
    @Autowired
    private HotelReviewService reviewService;

    @Autowired
    private HotelReviewDigestService digestService;

    /** 住客：退房后提交评分与评论 */
    @PostMapping
    public AjaxResult submit(@RequestBody HotelReview review)
    {
        return success(reviewService.submit(SecurityUtils.getUserId(), review));
    }

    /** 住客：我的全部评价 */
    @GetMapping("/my")
    public AjaxResult myReviews()
    {
        return success(reviewService.selectMyReviews(SecurityUtils.getUserId()));
    }

    /** 住客：查看某次入住的评价 */
    @GetMapping("/my/{checkinId}")
    public AjaxResult myReview(@PathVariable Long checkinId)
    {
        return success(reviewService.selectMyReview(checkinId, SecurityUtils.getUserId()));
    }

    /** 总评分（任何登录用户可看） */
    @GetMapping("/summary")
    public AjaxResult summary()
    {
        return success(reviewService.summary());
    }

    /**
     * 评论区顶部：AI 口碑摘要（住客与管理员共用，走缓存）
     */
    @GetMapping("/digest")
    public AjaxResult digest()
    {
        return success(digestService.digest(false));
    }

    /**
     * 管理员：跳过缓存，强制重新生成摘要
     */
    @RequiresPermissions("hotel:review:list")
    @GetMapping("/digest/refresh")
    public AjaxResult refreshDigest()
    {
        return success(digestService.digest(true));
    }

    /** 管理员：评价列表（只读，不提供删除） */
    @RequiresPermissions("hotel:review:list")
    @GetMapping("/list")
    public TableDataInfo list(HotelReview query)
    {
        startPage();
        List<HotelReview> list = reviewService.selectList(query);
        return getDataTable(list);
    }

    /** 住客：酒店评论区（匿名展示其他住客评价与酒店回复） */
    @GetMapping("/public")
    public TableDataInfo publicList(HotelReview query)
    {
        startPage();
        List<HotelReview> list = reviewService.selectList(query);
        for (HotelReview review : list)
        {
            review.setRoomNo(null);
            review.setOrderId(null);
            review.setCheckinId(null);
            review.setUserId(null);
            review.setCheckInTime(null);
            review.setCheckOutTime(null);
            review.setReplyBy(null);
        }
        return getDataTable(list);
    }

    /** 管理员：回复住客评价 */
    @RequiresPermissions("hotel:review:reply")
    @PutMapping("/reply")
    public AjaxResult reply(@RequestBody HotelReview review)
    {
        return success(reviewService.reply(review.getReviewId(), review.getReplyContent(), SecurityUtils.getUsername()));
    }
}
