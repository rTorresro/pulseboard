package com.pulseboard.service;

import com.pulseboard.dto.AlertResponse;
import com.pulseboard.entity.Task;
import com.pulseboard.entity.User;
import com.pulseboard.enums.AlertSeverity;
import com.pulseboard.enums.AlertType;
import com.pulseboard.enums.TaskStatus;
import com.pulseboard.repository.TaskRepository;
import com.pulseboard.repository.projection.ContextBreakdownProjection;
import com.pulseboard.repository.projection.StreakProjection;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AlertServiceTest {

    @Mock private TaskRepository taskRepository;
    @InjectMocks private AlertService alertService;

    // 19:00 UTC, so the "past 6pm UTC" gate for STREAK_AT_RISK is satisfied by default.
    private static final Instant NOW = Instant.parse("2026-06-01T19:00:00Z");

    /* ---------------- AT_RISK_TASK (deadline behaviour) ---------------- */

    /** A PLANNED task whose scheduledEnd is 2h from now should produce an AT_RISK_TASK alert. */
    @Test
    void getAlerts_atRiskTask_dueIn2Hours_returnsAlert() {
        // Arrange — repo returns a task whose end is inside the 3h window
        Instant scheduledEnd = NOW.plusSeconds(2 * 3600);
        Task t = Task.builder()
                .id(7L).user(User.builder().id(1L).build())
                .title("Ship report")
                .status(TaskStatus.PLANNED)
                .scheduledEnd(scheduledEnd)
                .build();
        when(taskRepository.findByUserIdAndStatusAndScheduledEndBetweenOrderByScheduledEndAsc(
                eq(1L), eq(TaskStatus.PLANNED), eq(NOW), eq(NOW.plusSeconds(3 * 3600))))
                .thenReturn(List.of(t));
        when(taskRepository.breakdownByContextSince(eq(1L), any(Instant.class))).thenReturn(List.of());
        StreakProjection emptyStreak = streak(0L, null);
        when(taskRepository.streakStats(1L)).thenReturn(emptyStreak);

        // Act
        List<AlertResponse> alerts = alertService.getActiveAlerts(1L, NOW);

        // Assert
        assertThat(alerts)
                .anyMatch(a -> a.type() == AlertType.AT_RISK_TASK
                        && a.relatedTaskId().equals(7L)
                        && a.severity() == AlertSeverity.WARNING
                        && a.message().contains("Ship report"));
    }

    /**
     * A task ending 5h from now is outside the 3h window — the repo query bounds [now, now+3h]
     * mean it won't be returned, so no alert. This test mirrors the real repo contract.
     */
    @Test
    void getAlerts_atRiskTask_dueIn5Hours_doesNotReturnAlert() {
        // Arrange — repo returns nothing for the 3h-window query (the 5h task is out of range)
        when(taskRepository.findByUserIdAndStatusAndScheduledEndBetweenOrderByScheduledEndAsc(
                eq(1L), eq(TaskStatus.PLANNED), eq(NOW), eq(NOW.plusSeconds(3 * 3600))))
                .thenReturn(List.of());
        when(taskRepository.breakdownByContextSince(eq(1L), any(Instant.class))).thenReturn(List.of());
        StreakProjection emptyStreak = streak(0L, null);
        when(taskRepository.streakStats(1L)).thenReturn(emptyStreak);

        // Act
        List<AlertResponse> alerts = alertService.getActiveAlerts(1L, NOW);

        // Assert
        assertThat(alerts).noneMatch(a -> a.type() == AlertType.AT_RISK_TASK);
    }

    /**
     * AT_RISK detection only queries PLANNED tasks — already-completed (or abandoned) tasks
     * never appear because the derived finder filters on status=PLANNED.
     */
    @Test
    void getAlerts_atRiskTask_alreadyCompletedTaskIsExcluded() {
        // Arrange
        when(taskRepository.findByUserIdAndStatusAndScheduledEndBetweenOrderByScheduledEndAsc(
                eq(1L), any(TaskStatus.class), any(Instant.class), any(Instant.class)))
                .thenReturn(List.of());
        when(taskRepository.breakdownByContextSince(eq(1L), any(Instant.class))).thenReturn(List.of());
        StreakProjection emptyStreak = streak(0L, null);
        when(taskRepository.streakStats(1L)).thenReturn(emptyStreak);

        // Act
        alertService.getActiveAlerts(1L, NOW);

        // Assert — repo was called with TaskStatus.PLANNED, never COMPLETED/ABANDONED
        ArgumentCaptor<TaskStatus> statusCaptor = ArgumentCaptor.forClass(TaskStatus.class);
        verify(taskRepository).findByUserIdAndStatusAndScheduledEndBetweenOrderByScheduledEndAsc(
                eq(1L), statusCaptor.capture(), any(Instant.class), any(Instant.class));
        assertThat(statusCaptor.getValue()).isEqualTo(TaskStatus.PLANNED);
    }

    /* ---------------- STREAK_AT_RISK ---------------- */

    /** STREAK_AT_RISK: currentStreak>=3, no completion today (lastCompletedDate=yesterday),
     *  current hour >=18:00 UTC. */
    @Test
    void getAlerts_streakAtRisk_streak3NoCompletionsTodayPast6pm() {
        // Arrange — yesterday relative to NOW (2026-06-01) is 2026-05-31
        when(taskRepository.findByUserIdAndStatusAndScheduledEndBetweenOrderByScheduledEndAsc(
                any(), any(), any(), any())).thenReturn(List.of());
        when(taskRepository.breakdownByContextSince(any(), any())).thenReturn(List.of());
        StreakProjection aliveStreak = streak(5L, LocalDate.parse("2026-05-31"));
        when(taskRepository.streakStats(1L)).thenReturn(aliveStreak);

        // Act
        List<AlertResponse> alerts = alertService.getActiveAlerts(1L, NOW);

        // Assert
        assertThat(alerts)
                .anyMatch(a -> a.type() == AlertType.STREAK_AT_RISK
                        && a.severity() == AlertSeverity.CRITICAL
                        && a.message().contains("5-day"));
    }

    /** Before 18:00 UTC the streak alert never fires, even if streak qualifies — protects the
     *  user from an "at risk" panic message that wouldn't be actionable yet. */
    @Test
    void getAlerts_streakAtRisk_doesNotFireBefore6pmUtc() {
        // Arrange — 15:00 UTC, well before 18:00 UTC
        Instant afternoon = Instant.parse("2026-06-01T15:00:00Z");
        when(taskRepository.findByUserIdAndStatusAndScheduledEndBetweenOrderByScheduledEndAsc(
                any(), any(), any(), any())).thenReturn(List.of());
        when(taskRepository.breakdownByContextSince(any(), any())).thenReturn(List.of());
        // streakStats deliberately not stubbed — service short-circuits before calling it

        // Act
        List<AlertResponse> alerts = alertService.getActiveAlerts(1L, afternoon);

        // Assert
        assertThat(alerts).noneMatch(a -> a.type() == AlertType.STREAK_AT_RISK);
    }

    /** Streak alert requires currentStreak >= 3 — a streak of 2 isn't worth panicking about. */
    @Test
    void getAlerts_streakAtRisk_doesNotFireWhenStreakBelow3() {
        // Arrange
        when(taskRepository.findByUserIdAndStatusAndScheduledEndBetweenOrderByScheduledEndAsc(
                any(), any(), any(), any())).thenReturn(List.of());
        when(taskRepository.breakdownByContextSince(any(), any())).thenReturn(List.of());
        StreakProjection shortStreak = streak(2L, LocalDate.parse("2026-05-31"));
        when(taskRepository.streakStats(1L)).thenReturn(shortStreak);

        // Act
        List<AlertResponse> alerts = alertService.getActiveAlerts(1L, NOW);

        // Assert
        assertThat(alerts).noneMatch(a -> a.type() == AlertType.STREAK_AT_RISK);
    }

    /** If a task was completed today, the streak isn't at risk — no alert even past 6pm. */
    @Test
    void getAlerts_streakAtRisk_completedToday_doesNotFire() {
        // Arrange
        when(taskRepository.findByUserIdAndStatusAndScheduledEndBetweenOrderByScheduledEndAsc(
                any(), any(), any(), any())).thenReturn(List.of());
        when(taskRepository.breakdownByContextSince(any(), any())).thenReturn(List.of());
        // lastCompletedDate = today (relative to NOW = 2026-06-01)
        StreakProjection completedToday = streak(5L, LocalDate.parse("2026-06-01"));
        when(taskRepository.streakStats(1L)).thenReturn(completedToday);

        // Act
        List<AlertResponse> alerts = alertService.getActiveAlerts(1L, NOW);

        // Assert
        assertThat(alerts).noneMatch(a -> a.type() == AlertType.STREAK_AT_RISK);
    }

    /* ---------------- PATTERN_WARNING ---------------- */

    /** PATTERN_WARNING fires when a context's completion rate over the 14-day window is < 40%. */
    @Test
    void getAlerts_patternWarning_belowThreshold_fires() {
        // Arrange — CREATIVE at 30% (3/10)
        ContextBreakdownProjection lowCreative = breakdown("CREATIVE", 10L, 3L);
        when(taskRepository.findByUserIdAndStatusAndScheduledEndBetweenOrderByScheduledEndAsc(
                any(), any(), any(), any())).thenReturn(List.of());
        when(taskRepository.breakdownByContextSince(eq(1L), any(Instant.class)))
                .thenReturn(List.of(lowCreative));
        StreakProjection emptyStreak = streak(0L, null);
        when(taskRepository.streakStats(1L)).thenReturn(emptyStreak);

        // Act
        List<AlertResponse> alerts = alertService.getActiveAlerts(1L, NOW);

        // Assert
        assertThat(alerts)
                .anyMatch(a -> a.type() == AlertType.PATTERN_WARNING
                        && a.severity() == AlertSeverity.INFO
                        && a.message().contains("CREATIVE")
                        && a.message().contains("30%"));
    }

    /** At exactly 40%, the threshold is not breached — no PATTERN_WARNING. */
    @Test
    void getAlerts_patternWarning_atThreshold_doesNotFire() {
        // Arrange — MEETING at 40% (4/10)
        ContextBreakdownProjection meeting = breakdown("MEETING", 10L, 4L);
        when(taskRepository.findByUserIdAndStatusAndScheduledEndBetweenOrderByScheduledEndAsc(
                any(), any(), any(), any())).thenReturn(List.of());
        when(taskRepository.breakdownByContextSince(eq(1L), any(Instant.class)))
                .thenReturn(List.of(meeting));
        StreakProjection emptyStreak = streak(0L, null);
        when(taskRepository.streakStats(1L)).thenReturn(emptyStreak);

        // Act
        List<AlertResponse> alerts = alertService.getActiveAlerts(1L, NOW);

        // Assert
        assertThat(alerts).noneMatch(a -> a.type() == AlertType.PATTERN_WARNING);
    }

    /* ---------------- helpers ---------------- */

    // Use lenient stubs — not every test path calls every getter; that's expected for shared
    // test fixtures and shouldn't trip Mockito's strict-stubbing checks.
    private static StreakProjection streak(Long current, LocalDate lastCompleted) {
        StreakProjection p = mock(StreakProjection.class);
        lenient().when(p.getCurrentStreak()).thenReturn(current);
        lenient().when(p.getLongestStreak()).thenReturn(current);
        lenient().when(p.getLastCompletedDate()).thenReturn(lastCompleted);
        return p;
    }

    private static ContextBreakdownProjection breakdown(String ct, Long total, Long completed) {
        ContextBreakdownProjection p = mock(ContextBreakdownProjection.class);
        lenient().when(p.getContextType()).thenReturn(ct);
        lenient().when(p.getTotal()).thenReturn(total);
        lenient().when(p.getCompleted()).thenReturn(completed);
        return p;
    }
}
