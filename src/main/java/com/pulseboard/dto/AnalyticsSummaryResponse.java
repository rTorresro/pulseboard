package com.pulseboard.dto;

import java.time.LocalDate;

public record AnalyticsSummaryResponse(
        LocalDate from,
        LocalDate to,
        long totalPlanned,
        long totalCompleted,
        long totalAbandoned,
        double completionRate,
        Double averageEnergyRating,
        Double planVsRealityGapMinutes
) {}
