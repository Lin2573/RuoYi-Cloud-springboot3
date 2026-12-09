package com.ruoyi.system.hotel.controller;

import java.util.List;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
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
import com.ruoyi.common.log.annotation.Log;
import com.ruoyi.common.log.enums.BusinessType;
import com.ruoyi.common.security.annotation.RequiresPermissions;
import com.ruoyi.common.security.utils.SecurityUtils;
import com.ruoyi.system.hotel.domain.HotelPricePolicy;
import com.ruoyi.system.hotel.service.HotelPriceService;

/**
 * 动态房价策略
 */
@RestController
@RequestMapping("/hotel/pricePolicy")
public class HotelPricePolicyController extends BaseController
{
    @Autowired
    private HotelPriceService priceService;

    @RequiresPermissions("hotel:pricePolicy:list")
    @GetMapping("/list")
    public TableDataInfo list(HotelPricePolicy policy)
    {
        startPage();
        List<HotelPricePolicy> list = priceService.selectPolicyList(policy);
        return getDataTable(list);
    }

    @RequiresPermissions("hotel:pricePolicy:query")
    @GetMapping("/{policyId}")
    public AjaxResult getInfo(@PathVariable Long policyId)
    {
        return success(priceService.selectPolicyById(policyId));
    }

    @RequiresPermissions("hotel:pricePolicy:add")
    @Log(title = "房价策略", businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult add(@Validated @RequestBody HotelPricePolicy policy)
    {
        policy.setCreateBy(SecurityUtils.getUsername());
        return toAjax(priceService.insertPolicy(policy));
    }

    @RequiresPermissions("hotel:pricePolicy:edit")
    @Log(title = "房价策略", businessType = BusinessType.UPDATE)
    @PutMapping
    public AjaxResult edit(@Validated @RequestBody HotelPricePolicy policy)
    {
        policy.setUpdateBy(SecurityUtils.getUsername());
        return toAjax(priceService.updatePolicy(policy));
    }

    @RequiresPermissions("hotel:pricePolicy:remove")
    @Log(title = "房价策略", businessType = BusinessType.DELETE)
    @DeleteMapping("/{policyIds}")
    public AjaxResult remove(@PathVariable Long[] policyIds)
    {
        return toAjax(priceService.deletePolicies(policyIds));
    }
}
