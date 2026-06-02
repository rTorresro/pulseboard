package com.pulseboard.service;

import com.pulseboard.dto.AlertResponse;
import com.pulseboard.entity.Task;
import com.pulseboard.enums.AlertSeverity;
import com.pulseboard.enums.AlertType;
import com.pulseboard.enums.TaskStatus;
import com.pulseboard.repository.TaskRepository;
import com.pulseboard.repository.projection.ContextBreakdownProjection;
import com.pulseboard.repository.projection.StreakProjection;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AlertService {

    private static final Duration AT_RISK_WINDOW = Duration.ofHours(3);
    private static final Duration PATTERN_WINDOW = Duration.ofDays(14);
    private static final double PATTERN_RATE_THRESHOLD = 0.40;
    private static final int STREAK_RISK_MIN = 3;
    private static final int STREAK_RISK_HOUR_UTC = 18;

    private final TaskRepository taskRepository;

    public List<AlertResponse> getActiveAlerts(Long userId) {
        return getActiveAlerts(userId, Instant.now());
    }

    /** Package-private overload that takes a fixed `now`, used by tests for time-deterministic assertions. */
    List<AlertResponse> getActiveAlerts(Long userId, Instant now) {
        List<AlertResponse> alerts = new ArrayList<>();
        alerts.addAll(detectAtRiskTasks(userId, now));
        alerts.addAll(detectPatternWarnings(userId, now));
        detectStreakAtRisk(userId, now).ifPresent(alerts::add);
        log.debug("Computed {} alerts for userId={}", alerts.size(), userId);
        return alerts;
    }

    private List<AlertResponse> detectAtRiskTasks(Long userId, Instant now) {
        Instant cutoff = now.plus(AT_RISK_WINDOW);
        List<Task> upcoming = taskRepository
                .findByUserIdAndStatusAndScheduledEndBetweenOrderByScheduledEndAsc(
                        userId, TaskStatus.PLANNED, now, cutoff);
        return upcoming.stream()
                .map(t -> {
                    long minutes = Math.max(0, Duration.between(now, t.getScheduledEnd()).toMinutes());
                    String when = minutes == 0
                            ? "due now"
                            : "due in " + minutes + (minutes == 1 ? " minute" : " minutes");
                    String message = "Task '%s' is %s".formatted(t.getTitle(), when);
                    return new AlertResponse(AlertType.AT_RISK_TASK, message, AlertSeverity.WARNING, t.getId());
                })
                .toList();
    }

    private List<AlertResponse> detectPatternWarnings(Long userId, Instant now) {
        Instant since = now.minus(PATTERN_WINDOW);
        return taskRepository.breakdownByContextSince(userId, since).stream()
                .map(this::asPatternAlert)
                .filter(Optional::isPresent)
                .map(Optional::get)
                .toList();
    }

    private Optional<AlertResponse> asPatternAlert(ContextBreakdownProjection row) {
        long total = row.getTotal() != null ? row.getTotal() : 0L;
        if (total == 0) {
            return Optional.empty();
        }
        long completed = row.getCompleted() != null ? row.getCompleted() : 0L;
        double rate = (double) completed / total;
        if (rate >= PATTERN_RATE_THRESHOLD) {
            return Optional.empty();
        }
        String message = "You rarely finish %s tasks (%.0f%% completed over the last 14 days)"
                .formatted(row.getContextType(), rate * 100);
        return Optional.of(new AlertResponse(AlertType.PATTERN_WARNING, message, AlertSeverity.INFO, null));
    }

    private Optional<AlertResponse> detectStreakAtRisk(Long userId, Instant now) {
        if (now.atZone(ZoneOffset.UTC).getHour() < STREAK_RISK_HOUR_UTC) {
            return Optional.empty();
        }

        StreakProjection streak = taskRepository.streakStats(userId);
        int current = streak.getCurrentStreak() != null ? streak.getCurrentStreak().intValue() : 0;
        if (current < STREAK_RISK_MIN) {
            return Optional.empty();
        }

        LocalDate today = now.atZone(ZoneOffset.UTC).toLocalDate();
        if (today.equals(streak.getLastCompletedDate())) {
            return Optional.empty();
        }

        String message = "Your %d-day streak is at risk — no completed tasks today".formatted(current);
        return Optional.of(new AlertResponse(AlertType.STREAK_AT_RISK, message, AlertSeverity.CRITICAL, null));
    }
}
