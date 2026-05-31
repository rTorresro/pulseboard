package com.pulseboard.dto;

import com.pulseboard.enums.AlertSeverity;
import com.pulseboard.enums.AlertType;

public record AlertResponse(
        AlertType type,
        String message,
        AlertSeverity severity,
        Long relatedTaskId
) {}
