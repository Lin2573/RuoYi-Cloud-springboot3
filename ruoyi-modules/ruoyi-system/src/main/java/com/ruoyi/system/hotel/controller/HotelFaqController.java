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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import com.ruoyi.common.core.web.controller.BaseController;
import com.ruoyi.common.core.web.domain.AjaxResult;
import com.ruoyi.common.core.web.page.TableDataInfo;
import com.ruoyi.common.log.annotation.Log;
import com.ruoyi.common.log.enums.BusinessType;
import com.ruoyi.common.security.annotation.RequiresPermissions;
import com.ruoyi.common.security.utils.SecurityUtils;
import com.ruoyi.system.hotel.domain.HotelFaq;
import com.ruoyi.system.hotel.service.HotelFaqService;

/**
 * 酒店政策问答（住客助手知识库）
 *
 * <p>读接口对住客开放（登录即可），写接口只给酒店管理员。</p>
 */
@RestController
@RequestMapping("/hotel/faq")
public class HotelFaqController extends BaseController
{
    @Autowired
    private HotelFaqService faqService;

    /** 住客端：上架问答列表（可按 category 筛选） */
    @GetMapping("/list")
    public AjaxResult list(HotelFaq faq)
    {
        return success(faqService.selectPublicList(faq));
    }

    /** 住客端 / 智能助手：关键词检索上架问答 */
    @GetMapping("/search")
    public AjaxResult search(@RequestParam(required = false) String keyword)
    {
        return success(faqService.search(keyword));
    }

    /** 管理端：全部问答（含下架） */
    @RequiresPermissions("hotel:faq:query")
    @GetMapping("/manage/list")
    public TableDataInfo manageList(HotelFaq faq)
    {
        startPage();
        List<HotelFaq> list = faqService.selectList(faq);
        return getDataTable(list);
    }

    @RequiresPermissions("hotel:faq:query")
    @GetMapping("/{faqId}")
    public AjaxResult getInfo(@PathVariable Long faqId)
    {
        return success(faqService.selectById(faqId));
    }

    @RequiresPermissions("hotel:faq:add")
    @Log(title = "政策问答", businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult add(@Validated @RequestBody HotelFaq faq)
    {
        faq.setCreateBy(SecurityUtils.getUsername());
        return toAjax(faqService.insert(faq));
    }

    @RequiresPermissions("hotel:faq:edit")
    @Log(title = "政策问答", businessType = BusinessType.UPDATE)
    @PutMapping
    public AjaxResult edit(@Validated @RequestBody HotelFaq faq)
    {
        faq.setUpdateBy(SecurityUtils.getUsername());
        return toAjax(faqService.update(faq));
    }

    @RequiresPermissions("hotel:faq:remove")
    @Log(title = "政策问答", businessType = BusinessType.DELETE)
    @DeleteMapping("/{faqIds}")
    public AjaxResult remove(@PathVariable Long[] faqIds)
    {
        return toAjax(faqService.delete(faqIds));
    }
}