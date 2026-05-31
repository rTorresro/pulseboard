package com.pulseboard.repository;

import com.pulseboard.entity.DailyLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface DailyLogRepository extends JpaRepository<DailyLog, Long> {
    Optional<DailyLog> findByUserIdAndDate(Long userId, LocalDate date);

    List<DailyLog> findByUserIdAndDateBetween(Long userId, LocalDate start, LocalDate end);
}
