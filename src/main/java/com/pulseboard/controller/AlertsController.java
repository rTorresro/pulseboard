package com.pulseboard.controller;

import com.pulseboard.dto.AlertResponse;
import com.pulseboard.security.SecurityUtils;
import com.pulseboard.service.AlertService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Slf4j
@RestController
@RequestMapping("/api/alerts")
@RequiredArgsConstructor
public class AlertsController {

    private final AlertService alertService;

    @GetMapping
    public List<AlertResponse> alerts() {
        Long userId = SecurityUtils.requireCurrentUserId();
        log.info("GET /api/alerts userId={}", userId);
        return alertService.getActiveAlerts(userId);
    }
}
