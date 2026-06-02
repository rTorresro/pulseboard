package com.pulseboard.controller;

import com.pulseboard.dto.AnalyticsSummaryResponse;
import com.pulseboard.dto.ContextBreakdownResponse;
import com.pulseboard.dto.PulseScoreResponse;
import com.pulseboard.dto.StreakResponse;
import com.pulseboard.dto.WeeklyEntry;
import com.pulseboard.security.SecurityUtils;
import com.pulseboard.service.AnalyticsService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.util.StopWatch;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.util.List;

import static org.springframework.http.HttpStatus.BAD_REQUEST;

@Slf4j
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
        StopWatch sw = new StopWatch();
        sw.start();
        try {
            Long userId = SecurityUtils.requireCurrentUserId();
            log.info("GET /api/analytics/summary userId={} from={} to={}", userId, from, to);
            if (to.isBefore(from)) {
                throw new ResponseStatusException(BAD_REQUEST, "'to' must be on or after 'from'");
            }
            return analyticsService.getSummary(userId, from, to);
        } finally {
            sw.stop();
            log.info("[PERF] GET /api/analytics/summary completed in {}ms", sw.getTotalTimeMillis());
        }
    }

    @GetMapping("/by-context")
    public List<ContextBreakdownResponse> byContext() {
        StopWatch sw = new StopWatch();
        sw.start();
        try {
            Long userId = SecurityUtils.requireCurrentUserId();
            log.info("GET /api/analytics/by-context userId={}", userId);
            return analyticsService.getByContext(userId);
        } finally {
            sw.stop();
            log.info("[PERF] GET /api/analytics/by-context completed in {}ms", sw.getTotalTimeMillis());
        }
    }

    @GetMapping("/streaks")
    public StreakResponse streaks() {
        Long userId = SecurityUtils.requireCurrentUserId();
        log.info("GET /api/analytics/streaks userId={}", userId);
        return analyticsService.getStreaks(userId);
    }

    @GetMapping("/weekly")
    public List<WeeklyEntry> weekly() {
        StopWatch sw = new StopWatch();
        sw.start();
        try {
            Long userId = SecurityUtils.requireCurrentUserId();
            log.info("GET /api/analytics/weekly userId={}", userId);
            return analyticsService.getWeekly(userId);
        } finally {
            sw.stop();
            log.info("[PERF] GET /api/analytics/weekly completed in {}ms", sw.getTotalTimeMillis());
        }
    }

    @GetMapping("/pulse-score/today")
    public PulseScoreResponse pulseScoreToday() {
        StopWatch sw = new StopWatch();
        sw.start();
        try {
            Long userId = SecurityUtils.requireCurrentUserId();
            log.info("GET /api/analytics/pulse-score/today userId={}", userId);
            return analyticsService.getTodayPulseScore(userId);
        } finally {
            sw.stop();
            log.info("[PERF] GET /api/analytics/pulse-score/today completed in {}ms", sw.getTotalTimeMillis());
        }
    }
}
