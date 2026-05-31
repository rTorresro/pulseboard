package com.pulseboard.repository.projection;

import java.time.LocalDate;

public interface StreakProjection {
    Long getCurrentStreak();

    Long getLongestStreak();

    LocalDate getLastCompletedDate();
}
