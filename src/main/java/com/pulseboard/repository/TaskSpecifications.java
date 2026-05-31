package com.pulseboard.repository;

import com.pulseboard.entity.Task;
import com.pulseboard.enums.ContextType;
import com.pulseboard.enums.TaskStatus;
import org.springframework.data.jpa.domain.Specification;

import java.time.Instant;

public final class TaskSpecifications {

    private TaskSpecifications() {}

    public static Specification<Task> byUserId(Long userId) {
        return (root, query, cb) -> cb.equal(root.get("user").get("id"), userId);
    }

    public static Specification<Task> hasStatus(TaskStatus status) {
        return (root, query, cb) -> cb.equal(root.get("status"), status);
    }

    public static Specification<Task> hasContextType(ContextType contextType) {
        return (root, query, cb) -> cb.equal(root.get("contextType"), contextType);
    }

    public static Specification<Task> scheduledStartFrom(Instant from) {
        return (root, query, cb) -> cb.greaterThanOrEqualTo(root.get("scheduledStart"), from);
    }

    public static Specification<Task> scheduledStartTo(Instant to) {
        return (root, query, cb) -> cb.lessThanOrEqualTo(root.get("scheduledStart"), to);
    }
}
