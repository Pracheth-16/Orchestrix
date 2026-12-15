package com.orchestrix.workflow.messaging;

import com.orchestrix.common.events.TaskCompletedEvent;
import com.orchestrix.common.events.TaskFailedEvent;
import com.orchestrix.common.logging.CorrelationIdUtil;
import com.orchestrix.common.messaging.RabbitConstants;
import com.orchestrix.workflow.service.WorkflowService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

/**
 * Subscribes to the two events task-execution-service can publish about a
 * task's outcome. This is the "listening" half of the core dependency
 * resolution loop described in the spec: workflow-service reacts to
 * TaskCompletedEvent by recomputing which downstream tasks are unblocked.
 */
@Component
public class TaskEventListener {

    private static final Logger log = LoggerFactory.getLogger(TaskEventListener.class);

    private final WorkflowService workflowService;

    public TaskEventListener(WorkflowService workflowService) {
        this.workflowService = workflowService;
    }

    @RabbitListener(queues = RabbitConstants.TASK_COMPLETED_QUEUE)
    public void onTaskCompleted(TaskCompletedEvent event) {
        CorrelationIdUtil.setCorrelationId(event.getCorrelationId());
        try {
            log.info("Received TaskCompletedEvent workflowId={} taskId={} durationMs={}",
                    event.getWorkflowId(), event.getTaskId(), event.getDurationMs());
            workflowService.handleTaskCompleted(event.getWorkflowId(), event.getTaskId());
        } finally {
            CorrelationIdUtil.clear();
        }
    }

    @RabbitListener(queues = RabbitConstants.TASK_FAILED_QUEUE)
    public void onTaskFailed(TaskFailedEvent event) {
        CorrelationIdUtil.setCorrelationId(event.getCorrelationId());
        try {
            log.info("Received TaskFailedEvent workflowId={} taskId={} retryCount={} finalFailure={}",
                    event.getWorkflowId(), event.getTaskId(), event.getRetryCount(), event.isFinalFailure());
            // Only a FINAL failure (retries exhausted) fails the workflow; intermediate
            // retry-attempt failures are logged for visibility but don't change workflow state.
            if (event.isFinalFailure()) {
                workflowService.handleTaskFailedFinal(event.getWorkflowId(), event.getTaskId(), event.getReason());
            }
        } finally {
            CorrelationIdUtil.clear();
        }
    }
}
