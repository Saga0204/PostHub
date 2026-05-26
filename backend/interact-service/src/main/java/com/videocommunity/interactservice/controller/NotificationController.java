package com.videocommunity.interactservice.controller;

import cn.dev33.satoken.stp.StpUtil;
import com.videocommunity.common.result.Result;
import com.videocommunity.starter.pathcollect.annotation.LoginCheck;
import com.videocommunity.interactservice.entity.Notification;
import com.videocommunity.interactservice.service.NotificationService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import javax.servlet.http.HttpServletRequest;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/notification")
@RequiredArgsConstructor
public class NotificationController {

    private final NotificationService notificationService;

    @LoginCheck
    @GetMapping("/list")
    public Result<List<Notification>> list(
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "20") Integer size,
            HttpServletRequest request) {
        Long userId = StpUtil.getLoginIdAsLong();
        return Result.ok(notificationService.getNotifications(userId, page, size));
    }

    @LoginCheck
    @GetMapping("/unread-count")
    public Result<Map<String, Object>> unreadCount(HttpServletRequest request) {
        Long userId = StpUtil.getLoginIdAsLong();
        Map<String, Object> map = new HashMap<>();
        map.put("count", notificationService.getUnreadCount(userId));
        return Result.ok(map);
    }

    @LoginCheck
    @PostMapping("/read/{id}")
    public Result<?> read(@PathVariable Long id, HttpServletRequest request) {
        Long userId = StpUtil.getLoginIdAsLong();
        notificationService.markRead(id, userId);
        return Result.ok();
    }

    @LoginCheck
    @PostMapping("/read-all")
    public Result<?> readAll(HttpServletRequest request) {
        Long userId = StpUtil.getLoginIdAsLong();
        notificationService.markAllRead(userId);
        return Result.ok();
    }
}
