package com.pulseboard.config;

import com.pulseboard.entity.Task;
import com.pulseboard.entity.User;
import com.pulseboard.enums.ContextType;
import com.pulseboard.enums.TaskStatus;
import com.pulseboard.repository.TaskRepository;
import com.pulseboard.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Inserts exactly 20 tasks designed to exercise the AT_RISK_TASK alert detector
 * (AlertService.detectAtRiskTasks — flags PLANNED tasks whose scheduledEnd falls
 * in [now, now + 3h]).
 *
 * Off by default. Enable per-run with:
 *   PULSEBOARD_DEADLINE_FIXTURE_ENABLED=true
 *
 * Idempotent: rows are tagged with a title prefix and any prior tagged rows for
 * the target user are deleted before re-insert.
 *
 * Expected outcome on /api/alerts immediately after load:
 *   - 12 of 20 rows match AT_RISK_TASK (PLANNED + scheduledEnd within 3h)
 *   - 4 are PLANNED but > 3h out (should NOT flag)
 *   - 4 are COMPLETED (should NOT flag)
 *   → 12 / 20 = 60% flagging rate
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "pulseboard.deadline-fixture.enabled", havingValue = "true")
public class DeadlineFixtureLoader implements CommandLineRunner {

    public static final String MARKER = "[FIX-DL]";

    private final TaskRepository taskRepository;
    private final UserRepository userRepository;

    @Value("${pulseboard.deadline-fixture.user-id:1}")
    private Long userId;

    /** A single fixture row spec. endOffsetMin is the offset from "now" to scheduledEnd. */
    private record Row(String tag, long endOffsetMin, TaskStatus status, ContextType ct) {}

    private static final List<Row> FIXTURE = List.of(
            // ===== 5 tasks due within 1 hour — should flag AT_RISK_TASK =====
            new Row("1h-a", 15, TaskStatus.PLANNED, ContextType.DEEP_FOCUS),
            new Row("1h-b", 25, TaskStatus.PLANNED, ContextType.ADMIN),
            new Row("1h-c", 35, TaskStatus.PLANNED, ContextType.CREATIVE),
            new Row("1h-d", 45, TaskStatus.PLANNED, ContextType.MEETING),
            new Row("1h-e", 58, TaskStatus.PLANNED, ContextType.OTHER),

            // ===== 4 tasks due within 2 hours — should flag =====
            new Row("2h-a",  75, TaskStatus.PLANNED, ContextType.DEEP_FOCUS),
            new Row("2h-b",  90, TaskStatus.PLANNED, ContextType.ADMIN),
            new Row("2h-c", 105, TaskStatus.PLANNED, ContextType.CREATIVE),
            new Row("2h-d", 118, TaskStatus.PLANNED, ContextType.MEETING),

            // ===== 3 tasks due within 3 hours (edge — service uses inclusive ≤ now+3h) =====
            new Row("3h-a", 135, TaskStatus.PLANNED, ContextType.DEEP_FOCUS),
            new Row("3h-b", 160, TaskStatus.PLANNED, ContextType.ADMIN),
            new Row("3h-c", 178, TaskStatus.PLANNED, ContextType.CREATIVE),

            // ===== 4 tasks due 4–6 hours out — should NOT flag =====
            new Row("4h",   240, TaskStatus.PLANNED, ContextType.DEEP_FOCUS),
            new Row("4.5h", 270, TaskStatus.PLANNED, ContextType.ADMIN),
            new Row("5h",   300, TaskStatus.PLANNED, ContextType.CREATIVE),
            new Row("6h",   360, TaskStatus.PLANNED, ContextType.MEETING),

            // ===== 4 already-completed tasks (past deadlines) — should NOT flag =====
            new Row("done-a",  -60, TaskStatus.COMPLETED, ContextType.DEEP_FOCUS),
            new Row("done-b", -120, TaskStatus.COMPLETED, ContextType.ADMIN),
            new Row("done-c", -180, TaskStatus.COMPLETED, ContextType.CREATIVE),
            new Row("done-d", -240, TaskStatus.COMPLETED, ContextType.MEETING)
    );

    @Override
    @Transactional
    public void run(String... args) {
        loadFixture();
    }

    public void loadFixture() {
        User user = userRepository.findById(userId).orElseThrow(() ->
                new IllegalStateException("Deadline fixture: user id=" + userId + " not found"));

        // Idempotent: drop any prior fixture rows for this user
        List<Task> previous = taskRepository.findByUserId(userId).stream()
                .filter(t -> t.getTitle() != null && t.getTitle().startsWith(MARKER))
                .toList();
        if (!previous.isEmpty()) {
            taskRepository.deleteAll(previous);
            log.info("Deadline fixture: cleared {} prior rows", previous.size());
        }

        Instant now = Instant.now();
        List<Task> batch = new ArrayList<>(FIXTURE.size());
        for (Row row : FIXTURE) {
            Instant end = now.plus(Duration.ofMinutes(row.endOffsetMin));
            Instant start = end.minus(Duration.ofMinutes(30));
            Task t = Task.builder()
                    .user(user)
                    .title(MARKER + " " + row.tag)
                    .description("Deadline fixture row")
                    .contextType(row.ct)
                    .status(row.status)
                    .scheduledStart(start)
                    .scheduledEnd(end)
                    .build();
            if (row.status == TaskStatus.COMPLETED) {
                t.setActualStart(start.plus(Duration.ofMinutes(2)));
                t.setActualEnd(end.minus(Duration.ofMinutes(3)));
                t.setEnergyRating(4);
            }
            batch.add(t);
        }
        taskRepository.saveAll(batch);

        long expectedFlagged = FIXTURE.stream()
                .filter(r -> r.status == TaskStatus.PLANNED
                          && r.endOffsetMin >= 0
                          && r.endOffsetMin <= 180)
                .count();
        log.info("Deadline fixture loaded: {} rows for userId={} — {} expected to flag AT_RISK_TASK",
                FIXTURE.size(), userId, expectedFlagged);
    }
}
