package com.pulseboard.service;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Pure-function tests for the pulse-score formula:
 *   pulseScore = round1( completionRate*50 + (energy/5)*30 + min(streak*2, 20) )
 */
class PulseScoreCalculatorTest {

    /** All three components at their max: 50*1.0 + 30*(5/5) + min(5*2, 20) = 50 + 30 + 10 = 90. */
    @Test
    void compute_fullCompletionMaxEnergy5DayStreak_returns90() {
        // Arrange / Act
        double score = PulseScoreCalculator.compute(1.0, 5.0, 5);
        // Assert
        assertThat(score).isEqualTo(90.0);
    }

    /** All inputs zero → score 0 (no NaN from 0/5). */
    @Test
    void compute_zeroValues_returnsZeroWithoutThrowing() {
        // Arrange / Act
        double score = PulseScoreCalculator.compute(0.0, 0.0, 0);
        // Assert
        assertThat(score).isEqualTo(0.0);
    }

    /** Streak bonus is capped at 20 even with a runaway streak. */
    @Test
    void compute_streakBonusCappedAt20() {
        // Arrange / Act
        // 50*1.0 + 30*(5/5) + min(100*2, 20) = 50 + 30 + 20 = 100 (not 50+30+200)
        double score = PulseScoreCalculator.compute(1.0, 5.0, 100);
        // Assert
        assertThat(score).isEqualTo(100.0);
    }

    /** Partial values exercise the full formula and one-decimal rounding. */
    @Test
    void compute_partialValues_appliesFormula() {
        // Arrange / Act
        // 50*0.5 + 30*(3/5) + min(2*2, 20) = 25 + 18 + 4 = 47
        double score = PulseScoreCalculator.compute(0.5, 3.0, 2);
        // Assert
        assertThat(score).isEqualTo(47.0);
    }

    /** Zero energy doesn't propagate NaN (0/5 = 0, not undefined). */
    @Test
    void compute_zeroEnergy_yieldsZeroEnergyComponent() {
        // Arrange / Act
        // 50*0.5 + 30*(0/5) + min(0*2, 20) = 25 + 0 + 0 = 25
        double score = PulseScoreCalculator.compute(0.5, 0.0, 0);
        // Assert
        assertThat(score).isEqualTo(25.0);
        assertThat(Double.isNaN(score)).isFalse();
    }
}
