package com.pulseboard.service;

public final class PulseScoreCalculator {

    private PulseScoreCalculator() {}

    public static double compute(double completionRate, double averageEnergyRating, int currentStreak) {
        double completionPoints = completionRate * 50.0;
        double energyPoints = (averageEnergyRating / 5.0) * 30.0;
        double streakBonus = Math.min(currentStreak * 2.0, 20.0);
        double total = completionPoints + energyPoints + streakBonus;
        return Math.round(total * 10.0) / 10.0;
    }
}
