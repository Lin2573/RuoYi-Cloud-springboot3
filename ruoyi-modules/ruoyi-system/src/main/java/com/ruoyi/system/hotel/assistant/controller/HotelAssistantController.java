package com.ruoyi.system.hotel.assistant.controller;

import java.util.List;
import java.io.IOException;
import java.io.PrintWriter;
import jakarta.servlet.http.HttpServletResponse;
import com.alibaba.fastjson2.JSON;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.ruoyi.common.core.web.controller.BaseController;
import com.ruoyi.common.core.web.domain.AjaxResult;
import com.ruoyi.common.security.annotation.RequiresPermissions;
import com.ruoyi.system.hotel.assistant.domain.AssistantChatForm;
import com.ruoyi.system.hotel.assistant.domain.AssistantReplyVo;
import com.ruoyi.system.hotel.assistant.service.HotelAssistantService;

/**
 * 酒店智能助手
 *
 * <p>住客、前台、管理员共用同一组接口，由后端根据登录角色决定：
 * 系统提示词、可用工具集、推荐问题、可用数据范围。前端不传角色，也不可指定。</p>
 */
@RestController
@RequestMapping("/hotel/assistant")
public class HotelAssistantController extends BaseController
{
    @Autowired
    private HotelAssistantService assistantService;

    /**
     * 提问
     */
    @RequiresPermissions("hotel:assistant:chat")
    @PostMapping("/chat")
    public AjaxResult chat(@RequestBody AssistantChatForm form)
    {
        AssistantReplyVo vo = assistantService.chat(form);
        return success(vo);
    }

    @RequiresPermissions("hotel:assistant:chat")
    @PostMapping(value = "/stream", produces = "text/event-stream")
    public void stream(@RequestBody AssistantChatForm form, HttpServletResponse response) throws IOException
    {
        response.setContentType("text/event-stream;charset=UTF-8");
        response.setHeader("Cache-Control", "no-store");
        response.setHeader("X-Accel-Buffering", "no");
        PrintWriter writer = response.getWriter();
        AssistantReplyVo reply = assistantService.chat(form, token -> {
            writer.write("data: " + JSON.toJSONString(Map.of("token", token)) + "\n\n");
            writer.flush();
        });
        writer.write("data: " + JSON.toJSONString(Map.of("reply", reply)) + "\n\n");
        writer.flush();
    }

    /**
     * 进入页面时的推荐提问（3 条）
     */
    @RequiresPermissions("hotel:assistant:chat")
    @GetMapping("/suggestions")
    public AjaxResult suggestions()
    {
        List<String> list = assistantService.suggestions();
        return success(list);
    }

    /**
     * 今日 token 用量与预算，便于观察成本
     */
    @RequiresPermissions("hotel:assistant:chat")
    @GetMapping("/usage")
    public AjaxResult usage()
    {
        return success(assistantService.usage());
    }

    /**
     * 清空当前会话
     */
    @RequiresPermissions("hotel:assistant:chat")
    @PostMapping("/reset")
    public AjaxResult reset(@RequestParam(required = false) String sessionId)
    {
        assistantService.reset(sessionId);
        return success();
    }
}
