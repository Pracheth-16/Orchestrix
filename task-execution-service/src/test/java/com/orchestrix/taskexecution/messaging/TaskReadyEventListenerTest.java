package com.orchestrix.taskexecution.messaging;

import com.orchestrix.common.events.TaskCompletedEvent;
import com.orchestrix.common.events.TaskFailedEvent;
import com.orchestrix.common.events.TaskReadyEvent;
import com.orchestrix.taskexecution.executor.TaskExecutionException;
import com.orchestrix.taskexecution.executor.TaskExecutionResult;
import com.orchestrix.taskexecution.executor.TaskExecutor;
import com.orchestrix.taskexecution.idempotency.IdempotencyGuard;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.test.util.ReflectionTestUtils;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Verifies the retry/backoff/idempotency loop in isolation (no real broker
 * or DB): a duplicate delivery must not execute the task twice, a
 * succeeding task must publish exactly one TaskCompletedEvent, and a task
 * that always fails must retry maxRetries times before publishing a final
 * TaskFailedEvent and routing to the DLQ.
 */
class TaskReadyEventListenerTest {

    private TaskExecutor taskExecutor;
    private IdempotencyGuard idempotencyGuard;
    private TaskEventPublisher eventPublisher;
    private TaskReadyEventListener listener;

    @BeforeEach
    void setUp() {
        taskExecutor = Mockito.mock(TaskExecutor.class);
        idempotencyGuard = Mockito.mock(IdempotencyGuard.class);
        eventPublisher = Mockito.mock(TaskEventPublisher.class);
        listener = new TaskReadyEventListener(taskExecutor, idempotencyGuard, eventPublisher);

        // Speed the test up: tiny backoff instead of the real 1s/2s/4s.
        ReflectionTestUtils.setField(listener, "maxRetries", 2);
        ReflectionTestUtils.setField(listener, "initialBackoffMs", 5L);
        ReflectionTestUtils.setField(listener, "backoffMultiplier", 1.0);
    }

    private TaskReadyEvent event() {
        return new TaskReadyEvent("corr-1", 100L, 200L, "send-email", 1);
    }

    @Test
    void duplicateDeliverySkipsExecutionEntirely() {
        when(idempotencyGuard.tryClaim(anyString())).thenReturn(false);

        listener.onTaskReady(event());

        verify(taskExecutor, never()).execute(any());
        verify(eventPublisher, never()).publishCompleted(any());
    }

    @Test
    void successfulExecutionPublishesExactlyOneCompletedEvent() {
        when(idempotencyGuard.tryClaim(anyString())).thenReturn(true);
        when(taskExecutor.execute(any())).thenReturn(TaskExecutionResult.success(42L));

        listener.onTaskReady(event());

        verify(taskExecutor, times(1)).execute(any());
        verify(eventPublisher, times(1)).publishCompleted(any(TaskCompletedEvent.class));
        verify(idempotencyGuard, times(1)).markProcessed(anyString());
        verify(eventPublisher, never()).publishFailed(any());
    }

    @Test
    void alwaysFailingTaskRetriesThenPublishesFinalFailureAndGoesToDlq() {
        when(idempotencyGuard.tryClaim(anyString())).thenReturn(true);
        when(taskExecutor.execute(any())).thenThrow(new TaskExecutionException("boom"));

        listener.onTaskReady(event());

        // maxRetries=2 -> attempts 1,2,3 all fail (1 initial + 2 retries), 3 TaskFailedEvents total
        verify(taskExecutor, times(3)).execute(any());
        verify(eventPublisher, times(3)).publishFailed(any(TaskFailedEvent.class));
        verify(eventPublisher, times(1)).sendToDeadLetterQueue(any());
        verify(idempotencyGuard, times(1)).markFailed(anyString());
        verify(eventPublisher, never()).publishCompleted(any());
    }
}
