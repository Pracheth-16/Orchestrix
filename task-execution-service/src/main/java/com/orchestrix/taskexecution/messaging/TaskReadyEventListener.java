package com.orchestrix.taskexecution.messaging;

import com.orchestrix.common.events.TaskCompletedEvent;
import com.orchestrix.common.events.TaskFailedEvent;
import com.orchestrix.common.events.TaskReadyEvent;
import com.orchestrix.common.logging.CorrelationIdUtil;
import com.orchestrix.common.messaging.RabbitConstants;
import com.orchestrix.taskexecution.executor.TaskExecutionContext;
import com.orchestrix.taskexecution.executor.TaskExecutionException;
import com.orchestrix.taskexecution.executor.TaskExecutionResult;
import com.orchestrix.taskexecution.executor.TaskExecutor;
import com.orchestrix.taskexecution.idempotency.IdempotencyGuard;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Consumes TaskReadyEvent. This is the busiest piece of the whole platform:
 *  1. Idempotency guard -- claim the event's idempotency key before doing
 *     anything else; if we've already seen it (redelivery after a crash, or
 *     a duplicate publish), skip silently.
 *  2. Execute the task via the pluggable TaskExecutor, retrying with
 *     exponential backoff on failure.
 *  3. On success: publish TaskCompletedEvent.
 *  4. On exhausting retries: publish a final TaskFailedEvent, mark the
 *     idempotency record FAILED, and forward the original event to the DLQ
 *     for inspection. We ack the message either way (no exception thrown
 *     back to the container) since we've already handled the failure
 *     ourselves -- letting the broker redeliver on top of our own retry
 *     loop would double the effective retry count.
 */
@Component
public class TaskReadyEventListener {

    private static final Logger log = LoggerFactory.getLogger(TaskReadyEventListener.class);

    private final TaskExecutor taskExecutor;
    private final IdempotencyGuard idempotencyGuard;
    private final TaskEventPublisher eventPublisher;

    @Value("${execution.retry.max-attempts:3}")
    private int maxRetries;

    @Value("${execution.retry.initial-backoff-ms:1000}")
    private long initialBackoffMs;

    @Value("${execution.retry.backoff-multiplier:2.0}")
    private double backoffMultiplier;

    public TaskReadyEventListener(TaskExecutor taskExecutor, IdempotencyGuard idempotencyGuard, TaskEventPublisher eventPublisher) {
        this.taskExecutor = taskExecutor;
        this.idempotencyGuard = idempotencyGuard;
        this.eventPublisher = eventPublisher;
    }

    @RabbitListener(queues = RabbitConstants.TASK_READY_QUEUE, concurrency = "3-6")
    public void onTaskReady(TaskReadyEvent event) {
        CorrelationIdUtil.setCorrelationId(event.getCorrelationId());
        try {
            handle(event);
        } finally {
            CorrelationIdUtil.clear();
        }
    }

    private void handle(TaskReadyEvent event) {
        log.info("Received TaskReadyEvent workflowId={} taskId={} taskName='{}' idempotencyKey={}",
                event.getWorkflowId(), event.getTaskId(), event.getTaskName(), event.getIdempotencyKey());

        if (!idempotencyGuard.tryClaim(event.getIdempotencyKey())) {
            return; // duplicate delivery -- already processed or currently being processed
        }

        TaskExecutionContext context = new TaskExecutionContext(
                event.getWorkflowId(), event.getTaskId(), event.getTaskName(), event.getCorrelationId(), event.getAttempt());

        long backoffMs = initialBackoffMs;
        int retryCount = 0;

        while (true) {
            try {
                TaskExecutionResult result = taskExecutor.execute(context);
                idempotencyGuard.markProcessed(event.getIdempotencyKey());
                eventPublisher.publishCompleted(new TaskCompletedEvent(
                        event.getCorrelationId(), event.getWorkflowId(), event.getTaskId(), result.getDurationMs()));
                return;
            } catch (TaskExecutionException e) {
                retryCount++;
                boolean exhausted = retryCount > maxRetries;
                log.warn("Task '{}' (taskId={}) attempt {}/{} failed: {}",
                        event.getTaskName(), event.getTaskId(), retryCount, maxRetries, e.getMessage());

                eventPublisher.publishFailed(new TaskFailedEvent(
                        event.getCorrelationId(), event.getWorkflowId(), event.getTaskId(),
                        e.getMessage(), retryCount, exhausted));

                if (exhausted) {
                    idempotencyGuard.markFailed(event.getIdempotencyKey());
                    eventPublisher.sendToDeadLetterQueue(event);
                    log.error("Task '{}' (taskId={}) exhausted {} retries, sent to DLQ", event.getTaskName(), event.getTaskId(), maxRetries);
                    return;
                }

                sleep(backoffMs);
                backoffMs = (long) (backoffMs * backoffMultiplier);
            }
        }
    }

    private void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
        }
    }
}
