package com.pulseboard.dto;

import com.pulseboard.enums.ContextType;

public record ContextBreakdownResponse(
        ContextType contextType,
        long total,
        long completed,
        double completionRate,
        Double averageEnergyRating
) {}
