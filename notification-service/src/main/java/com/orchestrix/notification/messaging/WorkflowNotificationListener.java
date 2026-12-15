package com.orchestrix.notification.messaging;

import com.orchestrix.common.events.TaskFailedEvent;
import com.orchestrix.common.events.WorkflowCompletedEvent;
import com.orchestrix.common.events.WorkflowFailedEvent;
import com.orchestrix.common.logging.CorrelationIdUtil;
import com.orchestrix.common.messaging.RabbitConstants;
import com.orchestrix.notification.notifier.NotificationSender;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

/**
 * Subscribes to the three workflow-level events notification-service cares
 * about: a workflow finishing successfully, a workflow failing, and an
 * individual task's retries being exhausted (surfaced early, ahead of the
 * workflow-level failure, so a user sees "task X is in trouble" promptly).
 */
@Component
public class WorkflowNotificationListener {

    private static final Logger log = LoggerFactory.getLogger(WorkflowNotificationListener.class);

    private final NotificationSender notificationSender;

    public WorkflowNotificationListener(NotificationSender notificationSender) {
        this.notificationSender = notificationSender;
    }

    @RabbitListener(queues = RabbitConstants.WORKFLOW_COMPLETED_QUEUE)
    public void onWorkflowCompleted(WorkflowCompletedEvent event) {
        CorrelationIdUtil.setCorrelationId(event.getCorrelationId());
        try {
            log.info("Workflow {} ('{}') completed successfully", event.getWorkflowId(), event.getWorkflowName());
            notificationSender.send(
                    String.valueOf(event.getOwnerUserId()),
                    "Workflow completed: " + event.getWorkflowName(),
                    "Your workflow '" + event.getWorkflowName() + "' (id=" + event.getWorkflowId() + ") finished successfully."
            );
        } finally {
            CorrelationIdUtil.clear();
        }
    }

    @RabbitListener(queues = RabbitConstants.WORKFLOW_FAILED_QUEUE)
    public void onWorkflowFailed(WorkflowFailedEvent event) {
        CorrelationIdUtil.setCorrelationId(event.getCorrelationId());
        try {
            log.warn("Workflow {} ('{}') FAILED: task {} - {}",
                    event.getWorkflowId(), event.getWorkflowName(), event.getFailedTaskId(), event.getReason());
            notificationSender.send(
                    String.valueOf(event.getOwnerUserId()),
                    "Workflow failed: " + event.getWorkflowName(),
                    "Your workflow '" + event.getWorkflowName() + "' (id=" + event.getWorkflowId()
                            + ") failed at task " + event.getFailedTaskId() + ": " + event.getReason()
            );
        } finally {
            CorrelationIdUtil.clear();
        }
    }

    @RabbitListener(queues = RabbitConstants.TASK_FAILED_NOTIFICATION_QUEUE)
    public void onTaskFailed(TaskFailedEvent event) {
        if (!event.isFinalFailure()) {
            return; // only surface a notification once retries are actually exhausted
        }
        CorrelationIdUtil.setCorrelationId(event.getCorrelationId());
        try {
            log.warn("Task {} on workflow {} exhausted retries ({}): {}",
                    event.getTaskId(), event.getWorkflowId(), event.getRetryCount(), event.getReason());
            notificationSender.send(
                    "workflow-owner", // task-level event doesn't carry ownerUserId; workflow-level event follows shortly with it
                    "Task failed after retries",
                    "Task " + event.getTaskId() + " on workflow " + event.getWorkflowId()
                            + " failed after " + event.getRetryCount() + " retries: " + event.getReason()
            );
        } finally {
            CorrelationIdUtil.clear();
        }
    }
}
