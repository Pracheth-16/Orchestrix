package com.orchestrix.workflow.messaging;

import com.orchestrix.common.events.TaskReadyEvent;
import com.orchestrix.common.events.WorkflowCompletedEvent;
import com.orchestrix.common.events.WorkflowFailedEvent;
import com.orchestrix.common.messaging.RabbitConstants;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;

@Component
public class WorkflowEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(WorkflowEventPublisher.class);

    private final RabbitTemplate rabbitTemplate;

    public WorkflowEventPublisher(RabbitTemplate rabbitTemplate) {
        this.rabbitTemplate = rabbitTemplate;
    }

    public void publishTaskReady(TaskReadyEvent event) {
        log.info("Publishing TaskReadyEvent workflowId={} taskId={} attempt={} correlationId={}",
                event.getWorkflowId(), event.getTaskId(), event.getAttempt(), event.getCorrelationId());
        rabbitTemplate.convertAndSend(RabbitConstants.ORCHESTRATION_EXCHANGE,
                RabbitConstants.TASK_READY_ROUTING_KEY, event);
    }

    public void publishWorkflowCompleted(WorkflowCompletedEvent event) {
        log.info("Publishing WorkflowCompletedEvent workflowId={} correlationId={}",
                event.getWorkflowId(), event.getCorrelationId());
        rabbitTemplate.convertAndSend(RabbitConstants.ORCHESTRATION_EXCHANGE,
                RabbitConstants.WORKFLOW_COMPLETED_ROUTING_KEY, event);
    }

    public void publishWorkflowFailed(WorkflowFailedEvent event) {
        log.info("Publishing WorkflowFailedEvent workflowId={} taskId={} correlationId={}",
                event.getWorkflowId(), event.getFailedTaskId(), event.getCorrelationId());
        rabbitTemplate.convertAndSend(RabbitConstants.ORCHESTRATION_EXCHANGE,
                RabbitConstants.WORKFLOW_FAILED_ROUTING_KEY, event);
    }
}
