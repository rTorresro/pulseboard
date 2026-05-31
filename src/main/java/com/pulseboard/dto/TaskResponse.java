package com.pulseboard.dto;

import com.pulseboard.entity.Task;
import com.pulseboard.enums.ContextType;
import com.pulseboard.enums.TaskStatus;

import java.time.Instant;

public record TaskResponse(
        Long id,
        Long userId,
        String title,
        String description,
        ContextType contextType,
        TaskStatus status,
        Instant scheduledStart,
        Instant scheduledEnd,
        Instant actualStart,
        Instant actualEnd,
        Integer energyRating,
        Instant createdAt
) {
    public static TaskResponse from(Task task) {
        return new TaskResponse(
                task.getId(),
                task.getUser().getId(),
                task.getTitle(),
                task.getDescription(),
                task.getContextType(),
                task.getStatus(),
                task.getScheduledStart(),
                task.getScheduledEnd(),
                task.getActualStart(),
                task.getActualEnd(),
                task.getEnergyRating(),
                task.getCreatedAt()
        );
    }
}
