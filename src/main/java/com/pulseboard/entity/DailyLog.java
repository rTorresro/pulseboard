package com.pulseboard.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

@Entity
@Table(
        name = "daily_logs",
        uniqueConstraints = @UniqueConstraint(columnNames = {"user_id", "date"})
)
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DailyLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(nullable = false)
    private LocalDate date;

    @Column(name = "pulse_score", nullable = false)
    private double pulseScore;

    @Column(name = "completion_rate", nullable = false)
    private double completionRate;

    @Column(name = "planned_count", nullable = false)
    private int plannedCount;

    @Column(name = "completed_count", nullable = false)
    private int completedCount;

    @Column(name = "abandoned_count", nullable = false)
    private int abandonedCount;
}
