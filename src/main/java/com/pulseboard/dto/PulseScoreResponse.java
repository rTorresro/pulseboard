package com.pulseboard.dto;

import java.time.LocalDate;

public record PulseScoreResponse(
        LocalDate date,
        double pulseScore,
        double completionRate,
        Double averageEnergyRating,
        int currentStreak,
        long plannedCount,
        long completedCount
) {}
