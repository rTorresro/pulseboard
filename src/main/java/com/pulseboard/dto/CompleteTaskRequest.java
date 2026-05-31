package com.pulseboard.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

import java.time.Instant;

public record CompleteTaskRequest(
        Instant actualStart,
        Instant actualEnd,
        @Min(1) @Max(5) Integer energyRating
) {
    public static CompleteTaskRequest empty() {
        return new CompleteTaskRequest(null, null, null);
    }
}
