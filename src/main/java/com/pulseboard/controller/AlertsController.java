package com.pulseboard.controller;

import com.pulseboard.dto.AlertResponse;
import com.pulseboard.security.SecurityUtils;
import com.pulseboard.service.AlertService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/alerts")
@RequiredArgsConstructor
public class AlertsController {

    private final AlertService alertService;

    @GetMapping
    public List<AlertResponse> alerts() {
        return alertService.getActiveAlerts(SecurityUtils.requireCurrentUserId());
    }
}
