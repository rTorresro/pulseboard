package com.pulseboard.repository;

import com.pulseboard.entity.Task;
import com.pulseboard.enums.TaskStatus;
import com.pulseboard.repository.projection.ContextBreakdownProjection;
import com.pulseboard.repository.projection.StreakProjection;
import com.pulseboard.repository.projection.SummaryProjection;
import com.pulseboard.repository.projection.WeeklyProjection;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;

@Repository
public interface TaskRepository extends JpaRepository<Task, Long>, JpaSpecificationExecutor<Task> {

    List<Task> findByUserId(Long userId);

    List<Task> findByUserIdAndStatus(Long userId, TaskStatus status);

    List<Task> findByUserIdAndStatusAndScheduledEndBetweenOrderByScheduledEndAsc(
            Long userId, TaskStatus status, Instant from, Instant to);

    @Query(value = """
            SELECT
              context_type AS "contextType",
              COUNT(*) AS "total",
              COUNT(*) FILTER (WHERE status = 'COMPLETED') AS "completed",
              AVG(energy_rating) FILTER (WHERE status = 'COMPLETED')
                AS "averageEnergyRating"
            FROM tasks
            WHERE user_id = :userId
              AND scheduled_start >= :sinceInstant
            GROUP BY context_type
            """, nativeQuery = true)
    List<ContextBreakdownProjection> breakdownByContextSince(
            @Param("userId") Long userId,
            @Param("sinceInstant") Instant sinceInstant
    );

    @Query(value = """
            SELECT
              COUNT(*) AS "totalPlanned",
              COUNT(*) FILTER (WHERE status = 'COMPLETED') AS "totalCompleted",
              COUNT(*) FILTER (WHERE status = 'ABANDONED') AS "totalAbandoned",
              AVG(energy_rating) FILTER (WHERE status = 'COMPLETED')
                AS "averageEnergyRating",
              AVG(EXTRACT(EPOCH FROM (actual_start - scheduled_start)) / 60.0)
                FILTER (
                  WHERE status = 'COMPLETED'
                    AND actual_start IS NOT NULL
                    AND scheduled_start IS NOT NULL
                ) AS "planVsRealityMinutes"
            FROM tasks
            WHERE user_id = :userId
              AND scheduled_start >= :fromInstant
              AND scheduled_start < :toInstant
            """, nativeQuery = true)
    SummaryProjection summarize(
            @Param("userId") Long userId,
            @Param("fromInstant") Instant fromInstant,
            @Param("toInstant") Instant toInstant
    );

    @Query(value = """
            SELECT
              context_type AS "contextType",
              COUNT(*) AS "total",
              COUNT(*) FILTER (WHERE status = 'COMPLETED') AS "completed",
              AVG(energy_rating) FILTER (WHERE status = 'COMPLETED')
                AS "averageEnergyRating"
            FROM tasks
            WHERE user_id = :userId
            GROUP BY context_type
            """, nativeQuery = true)
    List<ContextBreakdownProjection> breakdownByContext(@Param("userId") Long userId);

    @Query(value = """
            WITH days AS (
              SELECT DISTINCT
                (COALESCE(actual_end, created_at) AT TIME ZONE 'UTC')::date AS d
              FROM tasks
              WHERE user_id = :userId AND status = 'COMPLETED'
            ),
            grouped AS (
              SELECT
                d,
                d - ((ROW_NUMBER() OVER (ORDER BY d)) - 1)::int AS grp
              FROM days
            ),
            runs AS (
              SELECT MAX(d) AS run_end, COUNT(*) AS length
              FROM grouped
              GROUP BY grp
            )
            SELECT
              COALESCE((
                SELECT length FROM runs
                WHERE run_end >= CURRENT_DATE - 1
                ORDER BY run_end DESC
                LIMIT 1
              ), 0) AS "currentStreak",
              COALESCE((SELECT MAX(length) FROM runs), 0) AS "longestStreak",
              (SELECT MAX(d) FROM days) AS "lastCompletedDate"
            """, nativeQuery = true)
    StreakProjection streakStats(@Param("userId") Long userId);

    @Query(value = """
            WITH weeks AS (
              SELECT generate_series(
                (date_trunc('week', CURRENT_DATE) - INTERVAL '7 weeks')::date,
                date_trunc('week', CURRENT_DATE)::date,
                INTERVAL '1 week'
              )::date AS week_start
            )
            SELECT
              w.week_start AS "weekStart",
              COUNT(t.id) AS "plannedCount",
              COUNT(t.id) FILTER (WHERE t.status = 'COMPLETED') AS "completedCount",
              COUNT(t.id) FILTER (WHERE t.status = 'ABANDONED') AS "abandonedCount",
              AVG(t.energy_rating) FILTER (WHERE t.status = 'COMPLETED')
                AS "averageEnergyRating"
            FROM weeks w
            LEFT JOIN tasks t
              ON t.user_id = :userId
              AND t.scheduled_start >= w.week_start
              AND t.scheduled_start < w.week_start + INTERVAL '7 days'
            GROUP BY w.week_start
            ORDER BY w.week_start
            """, nativeQuery = true)
    List<WeeklyProjection> weeklyBreakdown(@Param("userId") Long userId);
}
