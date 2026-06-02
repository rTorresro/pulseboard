package com.pulseboard.controller;

import com.pulseboard.dto.CompleteTaskRequest;
import com.pulseboard.dto.CreateTaskRequest;
import com.pulseboard.dto.TaskResponse;
import com.pulseboard.dto.UpdateTaskRequest;
import com.pulseboard.enums.ContextType;
import com.pulseboard.enums.TaskStatus;
import com.pulseboard.security.SecurityUtils;
import com.pulseboard.service.TaskService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;

@Slf4j
@RestController
@RequestMapping("/api/tasks")
@RequiredArgsConstructor
public class TaskController {

    private final TaskService taskService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public TaskResponse create(@Valid @RequestBody CreateTaskRequest request) {
        Long userId = SecurityUtils.requireCurrentUserId();
        log.info("POST /api/tasks userId={} contextType={}", userId, request.contextType());
        return taskService.create(userId, request);
    }

    @GetMapping
    public List<TaskResponse> list(
            @RequestParam(required = false) TaskStatus status,
            @RequestParam(required = false) ContextType contextType,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to
    ) {
        Long userId = SecurityUtils.requireCurrentUserId();
        log.info("GET /api/tasks userId={} status={} contextType={} from={} to={}",
                userId, status, contextType, from, to);
        return taskService.list(userId, status, contextType, from, to);
    }

    @GetMapping("/{id}")
    public TaskResponse get(@PathVariable Long id) {
        Long userId = SecurityUtils.requireCurrentUserId();
        log.info("GET /api/tasks/{} userId={}", id, userId);
        return taskService.getOne(userId, id);
    }

    @PatchMapping("/{id}")
    public TaskResponse update(@PathVariable Long id, @Valid @RequestBody UpdateTaskRequest request) {
        Long userId = SecurityUtils.requireCurrentUserId();
        log.info("PATCH /api/tasks/{} userId={}", id, userId);
        return taskService.update(userId, id, request);
    }

    @PatchMapping("/{id}/complete")
    public TaskResponse complete(
            @PathVariable Long id,
            @Valid @RequestBody(required = false) CompleteTaskRequest request
    ) {
        Long userId = SecurityUtils.requireCurrentUserId();
        log.info("PATCH /api/tasks/{}/complete userId={}", id, userId);
        CompleteTaskRequest body = request != null ? request : CompleteTaskRequest.empty();
        return taskService.complete(userId, id, body);
    }

    @PatchMapping("/{id}/abandon")
    public TaskResponse abandon(@PathVariable Long id) {
        Long userId = SecurityUtils.requireCurrentUserId();
        log.info("PATCH /api/tasks/{}/abandon userId={}", id, userId);
        return taskService.abandon(userId, id);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        Long userId = SecurityUtils.requireCurrentUserId();
        log.info("DELETE /api/tasks/{} userId={}", id, userId);
        taskService.delete(userId, id);
        return ResponseEntity.noContent().build();
    }
}
