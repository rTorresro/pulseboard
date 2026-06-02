package com.pulseboard.service;

import com.pulseboard.dto.ContextBreakdownResponse;
import com.pulseboard.dto.PulseScoreResponse;
import com.pulseboard.enums.ContextType;
import com.pulseboard.repository.TaskRepository;
import com.pulseboard.repository.projection.ContextBreakdownProjection;
import com.pulseboard.repository.projection.StreakProjection;
import com.pulseboard.repository.projection.SummaryProjection;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AnalyticsServiceTest {

    @Mock private TaskRepository taskRepository;
    @InjectMocks private AnalyticsService analyticsService;

    /**
     * getByContext() always returns one entry per ContextType (5 total), with zero-fills for
     * categories that have no rows in the DB. Rates rescale to 0..1.
     */
    @Test
    void getCompletionRateByContext_returnsAllFiveContextsWithCorrectRates() {
        // Arrange
        ContextBreakdownProjection deepFocus = projection("DEEP_FOCUS", 10L, 8L, 4.0);
        ContextBreakdownProjection admin     = projection("ADMIN",      5L, 1L, null);
        when(taskRepository.breakdownByContext(1L)).thenReturn(List.of(deepFocus, admin));

        // Act
        List<ContextBreakdownResponse> result = analyticsService.getByContext(1L);

        // Assert — all 5 ContextType values appear, even those without DB rows
        assertThat(result).hasSize(5);

        ContextBreakdownResponse df = byCt(result, ContextType.DEEP_FOCUS);
        assertThat(df.total()).isEqualTo(10);
        assertThat(df.completed()).isEqualTo(8);
        assertThat(df.completionRate()).isEqualTo(0.8);
        assertThat(df.averageEnergyRating()).isEqualTo(4.0);

        ContextBreakdownResponse ad = byCt(result, ContextType.ADMIN);
        assertThat(ad.total()).isEqualTo(5);
        assertThat(ad.completed()).isEqualTo(1);
        assertThat(ad.completionRate()).isEqualTo(0.2);
        assertThat(ad.averageEnergyRating()).isNull();

        // Zero-filled for categories the DB didn't return
        ContextBreakdownResponse creative = byCt(result, ContextType.CREATIVE);
        assertThat(creative.total()).isZero();
        assertThat(creative.completed()).isZero();
        assertThat(creative.completionRate()).isZero();
        assertThat(creative.averageEnergyRating()).isNull();
    }

    /**
     * The pulse score for a user with no tasks today must be exactly 0 — not NaN, not negative,
     * and must not throw. This exercises the null-safe defaults in the service for empty data.
     */
    @Test
    void calculatePulseScore_zeroTasks_returnsZeroAndDoesNotThrow() {
        // Arrange — empty summary + empty streak
        SummaryProjection empty = mock(SummaryProjection.class);
        when(empty.getTotalPlanned()).thenReturn(0L);
        when(empty.getTotalCompleted()).thenReturn(0L);
        when(empty.getAverageEnergyRating()).thenReturn(null);
        when(taskRepository.summarize(eq(1L), any(Instant.class), any(Instant.class))).thenReturn(empty);

        StreakProjection noStreak = mock(StreakProjection.class);
        when(noStreak.getCurrentStreak()).thenReturn(0L);
        when(noStreak.getLongestStreak()).thenReturn(0L);
        when(noStreak.getLastCompletedDate()).thenReturn(null);
        when(taskRepository.streakStats(1L)).thenReturn(noStreak);

        // Act
        PulseScoreResponse r = analyticsService.getTodayPulseScore(1L);

        // Assert
        assertThat(r.pulseScore()).isZero();
        assertThat(r.completionRate()).isZero();
        assertThat(r.plannedCount()).isZero();
        assertThat(r.completedCount()).isZero();
        assertThat(r.currentStreak()).isZero();
        assertThat(r.averageEnergyRating()).isNull();
        assertThat(Double.isNaN(r.pulseScore())).isFalse();
    }

    /** Pulse score combines today's data with currentStreak via PulseScoreCalculator. */
    @Test
    void calculatePulseScore_typicalDay_appliesFormula() {
        // Arrange — 4/5 completed, avgEnergy 4.0, streak 3
        SummaryProjection s = mock(SummaryProjection.class);
        when(s.getTotalPlanned()).thenReturn(5L);
        when(s.getTotalCompleted()).thenReturn(4L);
        when(s.getAverageEnergyRating()).thenReturn(4.0);
        when(taskRepository.summarize(eq(1L), any(Instant.class), any(Instant.class))).thenReturn(s);

        StreakProjection streak = mock(StreakProjection.class);
        when(streak.getCurrentStreak()).thenReturn(3L);
        when(streak.getLongestStreak()).thenReturn(5L);
        when(streak.getLastCompletedDate()).thenReturn(null);
        when(taskRepository.streakStats(1L)).thenReturn(streak);

        // Act
        PulseScoreResponse r = analyticsService.getTodayPulseScore(1L);

        // Assert — 50*(4/5) + 30*(4/5) + min(3*2,20) = 40 + 24 + 6 = 70
        assertThat(r.pulseScore()).isEqualTo(70.0);
        assertThat(r.completionRate()).isEqualTo(0.8);
        assertThat(r.currentStreak()).isEqualTo(3);
    }

    private static ContextBreakdownResponse byCt(List<ContextBreakdownResponse> list, ContextType t) {
        return list.stream().filter(x -> x.contextType() == t).findFirst().orElseThrow();
    }

    private static ContextBreakdownProjection projection(String ct, Long total, Long done, Double avg) {
        ContextBreakdownProjection p = mock(ContextBreakdownProjection.class);
        when(p.getContextType()).thenReturn(ct);
        when(p.getTotal()).thenReturn(total);
        when(p.getCompleted()).thenReturn(done);
        when(p.getAverageEnergyRating()).thenReturn(avg);
        return p;
    }
}
