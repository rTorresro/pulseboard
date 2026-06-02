package com.pulseboard.service;

import com.pulseboard.dto.CompleteTaskRequest;
import com.pulseboard.dto.CreateTaskRequest;
import com.pulseboard.dto.TaskResponse;
import com.pulseboard.entity.Task;
import com.pulseboard.entity.User;
import com.pulseboard.enums.ContextType;
import com.pulseboard.enums.TaskStatus;
import com.pulseboard.repository.TaskRepository;
import com.pulseboard.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TaskServiceTest {

    @Mock private TaskRepository taskRepository;
    @Mock private UserRepository userRepository;
    @InjectMocks private TaskService taskService;

    private User user1;
    private User user2;

    @BeforeEach
    void setup() {
        user1 = User.builder().id(1L).email("a@x.com").name("A").password("h").build();
        user2 = User.builder().id(2L).email("b@x.com").name("B").password("h").build();
    }

    /** create() builds a Task referencing the userId from the JWT, sets status=PLANNED,
     *  copies all request fields, and persists via the repository. */
    @Test
    void createTask_happyPath_createsTaskWithCorrectUserId() {
        // Arrange
        when(userRepository.getReferenceById(1L)).thenReturn(user1);
        when(taskRepository.save(any(Task.class))).thenAnswer(inv -> {
            Task t = inv.getArgument(0);
            t.setId(42L);
            return t;
        });
        Instant start = Instant.parse("2026-06-01T10:00:00Z");
        Instant end   = Instant.parse("2026-06-01T11:00:00Z");
        CreateTaskRequest req = new CreateTaskRequest("My task", "desc",
                ContextType.DEEP_FOCUS, start, end);

        // Act
        TaskResponse result = taskService.create(1L, req);

        // Assert
        ArgumentCaptor<Task> captor = ArgumentCaptor.forClass(Task.class);
        verify(taskRepository).save(captor.capture());
        Task saved = captor.getValue();
        assertThat(saved.getUser().getId()).isEqualTo(1L);
        assertThat(saved.getTitle()).isEqualTo("My task");
        assertThat(saved.getDescription()).isEqualTo("desc");
        assertThat(saved.getContextType()).isEqualTo(ContextType.DEEP_FOCUS);
        assertThat(saved.getStatus()).isEqualTo(TaskStatus.PLANNED);
        assertThat(saved.getScheduledStart()).isEqualTo(start);
        assertThat(saved.getScheduledEnd()).isEqualTo(end);
        assertThat(result.userId()).isEqualTo(1L);
        assertThat(result.id()).isEqualTo(42L);
    }

    /** complete() flips status to COMPLETED and writes the provided
     *  actualStart, actualEnd, and energyRating onto the entity. */
    @Test
    void completeTask_happyPath_updatesStatusAndFields() {
        // Arrange
        Task existing = Task.builder()
                .id(10L).user(user1).title("t").contextType(ContextType.DEEP_FOCUS)
                .status(TaskStatus.PLANNED).build();
        when(taskRepository.findById(10L)).thenReturn(Optional.of(existing));
        Instant aStart = Instant.parse("2026-06-01T10:05:00Z");
        Instant aEnd   = Instant.parse("2026-06-01T11:00:00Z");
        CompleteTaskRequest req = new CompleteTaskRequest(aStart, aEnd, 4);

        // Act
        TaskResponse result = taskService.complete(1L, 10L, req);

        // Assert
        assertThat(existing.getStatus()).isEqualTo(TaskStatus.COMPLETED);
        assertThat(existing.getActualStart()).isEqualTo(aStart);
        assertThat(existing.getActualEnd()).isEqualTo(aEnd);
        assertThat(existing.getEnergyRating()).isEqualTo(4);
        assertThat(result.status()).isEqualTo(TaskStatus.COMPLETED);
    }

    /** abandon() flips a planned task's status to ABANDONED without touching timing fields. */
    @Test
    void abandonTask_happyPath_setsStatusAbandoned() {
        // Arrange
        Task existing = Task.builder()
                .id(11L).user(user1).title("t").contextType(ContextType.ADMIN)
                .status(TaskStatus.PLANNED).build();
        when(taskRepository.findById(11L)).thenReturn(Optional.of(existing));

        // Act
        TaskResponse result = taskService.abandon(1L, 11L);

        // Assert
        assertThat(existing.getStatus()).isEqualTo(TaskStatus.ABANDONED);
        assertThat(existing.getActualStart()).isNull();
        assertThat(existing.getActualEnd()).isNull();
        assertThat(result.status()).isEqualTo(TaskStatus.ABANDONED);
    }

    /**
     * complete() on a task owned by a different user throws ResponseStatusException(404).
     *
     * Note: the spec asked for AccessDeniedException, but TaskService intentionally throws 404
     * (not 403) for cross-user access — see API_CONTRACT.md. Returning 404 prevents an attacker
     * from learning which task IDs exist for other users. The test reflects the actual,
     * intentional behaviour.
     */
    @Test
    void completeTask_wrongUserId_throwsNotFound() {
        // Arrange — task is owned by user2, request is by user1
        Task otherUserTask = Task.builder()
                .id(99L).user(user2).title("not yours").contextType(ContextType.DEEP_FOCUS)
                .status(TaskStatus.PLANNED).build();
        when(taskRepository.findById(99L)).thenReturn(Optional.of(otherUserTask));

        // Act + Assert
        ResponseStatusException ex = catchThrowableOfType(
                () -> taskService.complete(1L, 99L, CompleteTaskRequest.empty()),
                ResponseStatusException.class);
        assertThat(ex).isNotNull();
        assertThat(ex.getStatusCode().value()).isEqualTo(404);
        assertThat(ex.getReason()).isEqualTo("Task not found");

        // Critically: no save should have occurred
        verify(taskRepository, never()).save(any());
    }

    /** Same security rule for read-by-id — accessing another user's task returns 404. */
    @Test
    void getTaskById_wrongUserId_throwsNotFound() {
        // Arrange
        Task otherUserTask = Task.builder()
                .id(99L).user(user2).title("not yours").contextType(ContextType.ADMIN)
                .status(TaskStatus.PLANNED).build();
        when(taskRepository.findById(99L)).thenReturn(Optional.of(otherUserTask));

        // Act + Assert
        ResponseStatusException ex = catchThrowableOfType(
                () -> taskService.getOne(1L, 99L),
                ResponseStatusException.class);
        assertThat(ex).isNotNull();
        assertThat(ex.getStatusCode().value()).isEqualTo(404);
        assertThat(ex.getReason()).isEqualTo("Task not found");
    }
}
