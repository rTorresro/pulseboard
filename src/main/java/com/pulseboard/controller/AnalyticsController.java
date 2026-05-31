package com.pulseboard.controller;

import com.pulseboard.dto.AnalyticsSummaryResponse;
import com.pulseboard.dto.ContextBreakdownResponse;
import com.pulseboard.dto.PulseScoreResponse;
import com.pulseboard.dto.StreakResponse;
import com.pulseboard.dto.WeeklyEntry;
import com.pulseboard.security.SecurityUtils;
import com.pulseboard.service.AnalyticsService;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.util.List;

import static org.springframework.http.HttpStatus.BAD_REQUEST;

@RestController
@RequestMapping("/api/analytics")
@RequiredArgsConstructor
public class AnalyticsController {

    private final AnalyticsService analyticsService;

    @GetMapping("/summary")
    public AnalyticsSummaryResponse summary(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to
    ) {
        if (to.isBefore(from)) {
            throw new ResponseStatusException(BAD_REQUEST, "'to' must be on or after 'from'");
        }
        return analyticsService.getSummary(SecurityUtils.requireCurrentUserId(), from, to);
    }

    @GetMapping("/by-context")
    public List<ContextBreakdownResponse> byContext() {
        return analyticsService.getByContext(SecurityUtils.requireCurrentUserId());
    }

    @GetMapping("/streaks")
    public StreakResponse streaks() {
        return analyticsService.getStreaks(SecurityUtils.requireCurrentUserId());
    }

    @GetMapping("/weekly")
    public List<WeeklyEntry> weekly() {
        return analyticsService.getWeekly(SecurityUtils.requireCurrentUserId());
    }

    @GetMapping("/pulse-score/today")
    public PulseScoreResponse pulseScoreToday() {
        return analyticsService.getTodayPulseScore(SecurityUtils.requireCurrentUserId());
    }
}
