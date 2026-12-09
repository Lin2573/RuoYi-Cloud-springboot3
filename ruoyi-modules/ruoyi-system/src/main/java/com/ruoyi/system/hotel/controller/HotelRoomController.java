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
import com.ruoyi.system.hotel.domain.HotelRoom;
import com.ruoyi.system.hotel.service.HotelRoomService;

/**
 * 房间管理 / 房态图
 */
@RestController
@RequestMapping("/hotel/room")
public class HotelRoomController extends BaseController
{
    @Autowired
    private HotelRoomService roomService;

    @RequiresPermissions("hotel:room:list")
    @GetMapping("/list")
    public TableDataInfo list(HotelRoom room)
    {
        startPage();
        List<HotelRoom> list = roomService.selectList(room);
        return getDataTable(list);
    }

    /** 前台房态图 */
    @RequiresPermissions("hotel:room:status")
    @GetMapping("/statusBoard")
    public AjaxResult statusBoard()
    {
        return success(roomService.statusBoard());
    }

    /** 某房型空闲房间（办理入住时选房） */
    @RequiresPermissions("hotel:checkin:list")
    @GetMapping("/available/{typeId}")
    public AjaxResult available(@PathVariable Long typeId)
    {
        return success(roomService.availableRooms(typeId));
    }

    @RequiresPermissions("hotel:room:query")
    @GetMapping("/{roomId}")
    public AjaxResult getInfo(@PathVariable Long roomId)
    {
        return success(roomService.selectById(roomId));
    }

    @RequiresPermissions("hotel:room:add")
    @Log(title = "房间管理", businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult add(@Validated @RequestBody HotelRoom room)
    {
        room.setCreateBy(SecurityUtils.getUsername());
        return toAjax(roomService.insert(room));
    }

    @RequiresPermissions("hotel:room:edit")
    @Log(title = "房间管理", businessType = BusinessType.UPDATE)
    @PutMapping
    public AjaxResult edit(@Validated @RequestBody HotelRoom room)
    {
        room.setUpdateBy(SecurityUtils.getUsername());
        return toAjax(roomService.update(room));
    }

    /** 修改房态：0空闲 2在住 3维修 4待清扫 */
    @RequiresPermissions("hotel:room:edit")
    @Log(title = "房态管理", businessType = BusinessType.UPDATE)
    @PutMapping("/status/{roomId}/{status}")
    public AjaxResult updateStatus(@PathVariable Long roomId, @PathVariable String status)
    {
        return toAjax(roomService.updateStatus(roomId, status));
    }

    @RequiresPermissions("hotel:room:remove")
    @Log(title = "房间管理", businessType = BusinessType.DELETE)
    @DeleteMapping("/{roomIds}")
    public AjaxResult remove(@PathVariable Long[] roomIds)
    {
        return toAjax(roomService.delete(roomIds));
    }
}
