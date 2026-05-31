package com.pulseboard.dto;

import com.pulseboard.enums.ContextType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;

public record CreateTaskRequest(
        @NotBlank @Size(max = 255) String title,
        @Size(max = 5000) String description,
        @NotNull ContextType contextType,
        Instant scheduledStart,
        Instant scheduledEnd
) {}
