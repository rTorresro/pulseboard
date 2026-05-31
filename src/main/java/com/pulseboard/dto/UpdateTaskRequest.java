package com.pulseboard.dto;

import com.pulseboard.enums.ContextType;
import jakarta.validation.constraints.Size;

import java.time.Instant;

public record UpdateTaskRequest(
        @Size(min = 1, max = 255) String title,
        @Size(max = 5000) String description,
        ContextType contextType,
        Instant scheduledStart,
        Instant scheduledEnd
) {}
