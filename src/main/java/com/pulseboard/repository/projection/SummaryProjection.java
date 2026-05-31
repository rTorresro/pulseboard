package com.pulseboard.repository.projection;

public interface SummaryProjection {
    Long getTotalPlanned();

    Long getTotalCompleted();

    Long getTotalAbandoned();

    Double getAverageEnergyRating();

    Double getPlanVsRealityMinutes();
}
