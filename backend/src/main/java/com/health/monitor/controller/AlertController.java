package com.health.monitor.controller;

import com.health.monitor.entity.AlertRecord;
import com.health.monitor.service.AlertService;
import com.health.monitor.vo.Result;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/alert")
@RequiredArgsConstructor
public class AlertController {

    private final AlertService alertService;

    @GetMapping("/list")
    public Result<List<AlertRecord>> getAll(HttpServletRequest request) {
        Long userId = (Long) request.getAttribute("currentUserId");
        return Result.success(alertService.getAllAlerts(userId));
    }

    @GetMapping("/unread")
    public Result<List<AlertRecord>> getUnread(HttpServletRequest request) {
        Long userId = (Long) request.getAttribute("currentUserId");
        return Result.success(alertService.getUnreadAlerts(userId));
    }

    @PostMapping("/read-all")
    public Result<Void> markAllRead(HttpServletRequest request) {
        Long userId = (Long) request.getAttribute("currentUserId");
        alertService.markAllRead(userId);
        return Result.success();
    }
}