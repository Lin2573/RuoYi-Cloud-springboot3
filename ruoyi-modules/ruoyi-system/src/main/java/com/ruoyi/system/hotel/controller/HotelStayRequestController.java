package com.ruoyi.system.hotel.controller;

import java.util.List;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import com.ruoyi.common.core.web.controller.BaseController;
import com.ruoyi.common.core.web.domain.AjaxResult;
import com.ruoyi.common.core.web.page.TableDataInfo;
import com.ruoyi.common.security.annotation.RequiresPermissions;
import com.ruoyi.common.security.utils.SecurityUtils;
import com.ruoyi.system.hotel.domain.HotelStayRequest;
import com.ruoyi.system.hotel.domain.form.StayRequestForm;
import com.ruoyi.system.hotel.service.HotelStayRequestService;

/**
 * 住客：续住 / 退房申请
 */
@RestController
@RequestMapping("/hotel/stayRequest")
public class HotelStayRequestController extends BaseController
{
    @Autowired
    private HotelStayRequestService requestService;

    /** 申请续住（生成待支付申请） */
    @PostMapping("/extend")
    public AjaxResult extend(@RequestBody StayRequestForm form)
    {
        return success(requestService.requestExtend(SecurityUtils.getUserId(), form));
    }

    /** 申请退房（记录申请并完成退房） */
    @PostMapping("/checkout")
    public AjaxResult checkout(@RequestBody StayRequestForm form)
    {
        return success(requestService.requestCheckout(SecurityUtils.getUserId(), form));
    }

    /** 续住费用支付信息 */
    @PostMapping("/{requestId}/pay")
    public AjaxResult pay(@PathVariable Long requestId)
    {
        return success(requestService.payInfo(requestId, SecurityUtils.getUserId()));
    }

    /** 模拟支付续住费用 */
    @PostMapping("/mock/{payNo}/success")
    public AjaxResult mockSuccess(@PathVariable String payNo)
    {
        return success(requestService.mockPaid(payNo, SecurityUtils.getUserId()));
    }

    /** 我的申请记录 */
    @GetMapping("/my")
    public AjaxResult my()
    {
        return success(requestService.selectMyRequests(SecurityUtils.getUserId()));
    }

    /**
     * 前台/管理员：续住与退房申请列表。
     *
     * <p>住客提交的申请原先只有住客自己能看（/my），前台无法跟进，
     * 这里补一个带权限的列表接口。可按 requestType（1续住 2退房）、status（0待处理 1已完成 2已取消）筛选。</p>
     */
    @RequiresPermissions("hotel:stayRequest:list")
    @GetMapping("/list")
    public TableDataInfo list(HotelStayRequest query)
    {
        startPage();
        List<HotelStayRequest> list = requestService.selectList(query);
        return getDataTable(list);
    }
}
