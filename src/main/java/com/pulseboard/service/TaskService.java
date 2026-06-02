package com.pulseboard.service;

import com.pulseboard.dto.CompleteTaskRequest;
import com.pulseboard.dto.CreateTaskRequest;
import com.pulseboard.dto.TaskResponse;
import com.pulseboard.dto.UpdateTaskRequest;
import com.pulseboard.entity.Task;
import com.pulseboard.entity.User;
import com.pulseboard.enums.ContextType;
import com.pulseboard.enums.TaskStatus;
import com.pulseboard.repository.TaskRepository;
import com.pulseboard.repository.TaskSpecifications;
import com.pulseboard.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.List;

import static org.springframework.http.HttpStatus.NOT_FOUND;

@Slf4j
@Service
@RequiredArgsConstructor
public class TaskService {

    private final TaskRepository taskRepository;
    private final UserRepository userRepository;

    @Transactional
    public TaskResponse create(Long userId, CreateTaskRequest req) {
        User user = userRepository.getReferenceById(userId);
        Task task = Task.builder()
                .user(user)
                .title(req.title())
                .description(req.description())
                .contextType(req.contextType())
                .status(TaskStatus.PLANNED)
                .scheduledStart(req.scheduledStart())
                .scheduledEnd(req.scheduledEnd())
                .build();
        Task saved = taskRepository.save(task);
        log.info("Task created: id={} userId={} contextType={} title='{}'",
                saved.getId(), userId, saved.getContextType(), saved.getTitle());
        return TaskResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public List<TaskResponse> list(
            Long userId,
            TaskStatus status,
            ContextType contextType,
            Instant from,
            Instant to
    ) {
        Specification<Task> spec = TaskSpecifications.byUserId(userId);
        if (status != null) {
            spec = spec.and(TaskSpecifications.hasStatus(status));
        }
        if (contextType != null) {
            spec = spec.and(TaskSpecifications.hasContextType(contextType));
        }
        if (from != null) {
            spec = spec.and(TaskSpecifications.scheduledStartFrom(from));
        }
        if (to != null) {
            spec = spec.and(TaskSpecifications.scheduledStartTo(to));
        }
        return taskRepository.findAll(spec).stream()
                .map(TaskResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public TaskResponse getOne(Long userId, Long taskId) {
        return TaskResponse.from(findOwned(userId, taskId));
    }

    @Transactional
    public TaskResponse update(Long userId, Long taskId, UpdateTaskRequest req) {
        Task task = findOwned(userId, taskId);
        if (req.title() != null) task.setTitle(req.title());
        if (req.description() != null) task.setDescription(req.description());
        if (req.contextType() != null) task.setContextType(req.contextType());
        if (req.scheduledStart() != null) task.setScheduledStart(req.scheduledStart());
        if (req.scheduledEnd() != null) task.setScheduledEnd(req.scheduledEnd());
        log.info("Task updated: id={} userId={}", taskId, userId);
        return TaskResponse.from(task);
    }

    @Transactional
    public TaskResponse complete(Long userId, Long taskId, CompleteTaskRequest req) {
        Task task = findOwned(userId, taskId);
        task.setStatus(TaskStatus.COMPLETED);
        if (req.actualStart() != null) task.setActualStart(req.actualStart());
        if (req.actualEnd() != null) task.setActualEnd(req.actualEnd());
        if (req.energyRating() != null) task.setEnergyRating(req.energyRating());
        log.info("Task completed: id={} userId={} energyRating={}",
                taskId, userId, req.energyRating());
        return TaskResponse.from(task);
    }

    @Transactional
    public TaskResponse abandon(Long userId, Long taskId) {
        Task task = findOwned(userId, taskId);
        task.setStatus(TaskStatus.ABANDONED);
        log.info("Task abandoned: id={} userId={}", taskId, userId);
        return TaskResponse.from(task);
    }

    @Transactional
    public void delete(Long userId, Long taskId) {
        Task task = findOwned(userId, taskId);
        taskRepository.delete(task);
        log.info("Task deleted: id={} userId={}", taskId, userId);
    }

    private Task findOwned(Long userId, Long taskId) {
        Task task = taskRepository.findById(taskId)
                .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Task not found"));
        if (!task.getUser().getId().equals(userId)) {
            throw new ResponseStatusException(NOT_FOUND, "Task not found");
        }
        return task;
    }
}
