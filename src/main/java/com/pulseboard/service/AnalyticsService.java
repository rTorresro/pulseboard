package com.pulseboard.service;

import com.pulseboard.dto.AnalyticsSummaryResponse;
import com.pulseboard.dto.ContextBreakdownResponse;
import com.pulseboard.dto.PulseScoreResponse;
import com.pulseboard.dto.StreakResponse;
import com.pulseboard.dto.WeeklyEntry;
import com.pulseboard.enums.ContextType;
import com.pulseboard.repository.TaskRepository;
import com.pulseboard.repository.projection.ContextBreakdownProjection;
import com.pulseboard.repository.projection.StreakProjection;
import com.pulseboard.repository.projection.SummaryProjection;
import com.pulseboard.repository.projection.WeeklyProjection;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AnalyticsService {

    private final TaskRepository taskRepository;

    public AnalyticsSummaryResponse getSummary(Long userId, LocalDate from, LocalDate to) {
        log.debug("Computing summary: userId={} from={} to={}", userId, from, to);
        SummaryProjection p = taskRepository.summarize(userId, dayStart(from), dayStart(to.plusDays(1)));
        long planned = nullToZero(p.getTotalPlanned());
        long completed = nullToZero(p.getTotalCompleted());
        long abandoned = nullToZero(p.getTotalAbandoned());
        double completionRate = planned > 0 ? (double) completed / planned : 0.0;
        return new AnalyticsSummaryResponse(
                from,
                to,
                planned,
                completed,
                abandoned,
                completionRate,
                p.getAverageEnergyRating(),
                p.getPlanVsRealityMinutes()
        );
    }

    public List<ContextBreakdownResponse> getByContext(Long userId) {
        Map<ContextType, ContextBreakdownProjection> byType = new EnumMap<>(ContextType.class);
        for (ContextBreakdownProjection row : taskRepository.breakdownByContext(userId)) {
            byType.put(ContextType.valueOf(row.getContextType()), row);
        }
        return Arrays.stream(ContextType.values())
                .map(ct -> {
                    ContextBreakdownProjection row = byType.get(ct);
                    if (row == null) {
                        return new ContextBreakdownResponse(ct, 0L, 0L, 0.0, null);
                    }
                    long total = nullToZero(row.getTotal());
                    long completed = nullToZero(row.getCompleted());
                    double rate = total > 0 ? (double) completed / total : 0.0;
                    return new ContextBreakdownResponse(ct, total, completed, rate, row.getAverageEnergyRating());
                })
                .toList();
    }

    public StreakResponse getStreaks(Long userId) {
        StreakProjection p = taskRepository.streakStats(userId);
        return new StreakResponse(
                toInt(p.getCurrentStreak()),
                toInt(p.getLongestStreak()),
                p.getLastCompletedDate()
        );
    }

    public List<WeeklyEntry> getWeekly(Long userId) {
        int currentStreak = getStreaks(userId).currentStreak();
        return taskRepository.weeklyBreakdown(userId).stream()
                .map(w -> buildWeeklyEntry(w, currentStreak))
                .toList();
    }

    public PulseScoreResponse getTodayPulseScore(Long userId) {
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        SummaryProjection p = taskRepository.summarize(userId, dayStart(today), dayStart(today.plusDays(1)));
        int currentStreak = getStreaks(userId).currentStreak();

        long planned = nullToZero(p.getTotalPlanned());
        long completed = nullToZero(p.getTotalCompleted());
        double completionRate = planned > 0 ? (double) completed / planned : 0.0;
        Double avgEnergy = p.getAverageEnergyRating();
        double pulseScore = PulseScoreCalculator.compute(
                completionRate,
                avgEnergy != null ? avgEnergy : 0.0,
                currentStreak
        );

        return new PulseScoreResponse(
                today,
                pulseScore,
                completionRate,
                avgEnergy,
                currentStreak,
                planned,
                completed
        );
    }

    private WeeklyEntry buildWeeklyEntry(WeeklyProjection w, int currentStreak) {
        long planned = nullToZero(w.getPlannedCount());
        long completed = nullToZero(w.getCompletedCount());
        long abandoned = nullToZero(w.getAbandonedCount());
        double rate = planned > 0 ? (double) completed / planned : 0.0;
        Double avgEnergy = w.getAverageEnergyRating();
        double pulse = PulseScoreCalculator.compute(rate, avgEnergy != null ? avgEnergy : 0.0, currentStreak);
        return new WeeklyEntry(w.getWeekStart(), planned, completed, abandoned, rate, pulse);
    }

    private static long nullToZero(Long v) {
        return v != null ? v : 0L;
    }

    private static int toInt(Long v) {
        return v != null ? v.intValue() : 0;
    }

    private static Instant dayStart(LocalDate d) {
        return d.atStartOfDay(ZoneOffset.UTC).toInstant();
    }
}
