package com.pulseboard.repository.projection;

public interface ContextBreakdownProjection {
    String getContextType();

    Long getTotal();

    Long getCompleted();

    Double getAverageEnergyRating();
}
