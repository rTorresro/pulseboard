package com.pulseboard.repository.projection;

import java.time.LocalDate;

public interface WeeklyProjection {
    LocalDate getWeekStart();

    Long getPlannedCount();

    Long getCompletedCount();

    Long getAbandonedCount();

    Double getAverageEnergyRating();
}
