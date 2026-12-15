package com.orchestrix.taskexecution.messaging;

import com.orchestrix.common.events.TaskCompletedEvent;
import com.orchestrix.common.events.TaskFailedEvent;
import com.orchestrix.common.messaging.RabbitConstants;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;

@Component
public class TaskEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(TaskEventPublisher.class);

    private final RabbitTemplate rabbitTemplate;

    public TaskEventPublisher(RabbitTemplate rabbitTemplate) {
        this.rabbitTemplate = rabbitTemplate;
    }

    public void publishCompleted(TaskCompletedEvent event) {
        log.info("Publishing TaskCompletedEvent workflowId={} taskId={} durationMs={}",
                event.getWorkflowId(), event.getTaskId(), event.getDurationMs());
        rabbitTemplate.convertAndSend(RabbitConstants.ORCHESTRATION_EXCHANGE,
                RabbitConstants.TASK_COMPLETED_ROUTING_KEY, event);
    }

    public void publishFailed(TaskFailedEvent event) {
        log.info("Publishing TaskFailedEvent workflowId={} taskId={} retryCount={} finalFailure={}",
                event.getWorkflowId(), event.getTaskId(), event.getRetryCount(), event.isFinalFailure());
        rabbitTemplate.convertAndSend(RabbitConstants.ORCHESTRATION_EXCHANGE,
                RabbitConstants.TASK_FAILED_ROUTING_KEY, event);
    }

    /** Manually routes an exhausted task to the DLQ for inspection, alongside the final TaskFailedEvent. */
    public void sendToDeadLetterQueue(Object payload) {
        log.warn("Routing exhausted task payload to dead-letter queue: {}", payload);
        rabbitTemplate.convertAndSend(RabbitConstants.DLX_EXCHANGE, RabbitConstants.DLQ_ROUTING_KEY, payload);
    }
}
