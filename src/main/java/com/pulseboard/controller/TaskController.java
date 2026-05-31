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
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;

@RestController
@RequestMapping("/api/tasks")
@RequiredArgsConstructor
public class TaskController {

    private final TaskService taskService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public TaskResponse create(@Valid @RequestBody CreateTaskRequest request) {
        return taskService.create(SecurityUtils.requireCurrentUserId(), request);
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
        return taskService.list(SecurityUtils.requireCurrentUserId(), status, contextType, from, to);
    }

    @GetMapping("/{id}")
    public TaskResponse get(@PathVariable Long id) {
        return taskService.getOne(SecurityUtils.requireCurrentUserId(), id);
    }

    @PatchMapping("/{id}")
    public TaskResponse update(@PathVariable Long id, @Valid @RequestBody UpdateTaskRequest request) {
        return taskService.update(SecurityUtils.requireCurrentUserId(), id, request);
    }

    @PatchMapping("/{id}/complete")
    public TaskResponse complete(
            @PathVariable Long id,
            @Valid @RequestBody(required = false) CompleteTaskRequest request
    ) {
        CompleteTaskRequest body = request != null ? request : CompleteTaskRequest.empty();
        return taskService.complete(SecurityUtils.requireCurrentUserId(), id, body);
    }

    @PatchMapping("/{id}/abandon")
    public TaskResponse abandon(@PathVariable Long id) {
        return taskService.abandon(SecurityUtils.requireCurrentUserId(), id);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        taskService.delete(SecurityUtils.requireCurrentUserId(), id);
        return ResponseEntity.noContent().build();
    }
}
