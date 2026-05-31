package com.pulseboard.dto;

import java.time.LocalDate;

public record WeeklyEntry(
        LocalDate weekStart,
        long plannedCount,
        long completedCount,
        long abandonedCount,
        double completionRate,
        double pulseScore
) {}
