package com.orchestrix.common.events;

/**
 * Published by task-execution-service when a task's execution throws.
 * If retryCount < maxRetries, task-execution-service schedules a retry with
 * exponential backoff internally and does NOT publish this event for the
 * retry attempt itself; this event marks a single retry attempt failing.
 * finalFailure=true means retries are exhausted, the task went to the DLQ,
 * and notification-service / workflow-service should treat the whole
 * workflow as failed.
 */
public class TaskFailedEvent extends BaseEvent {

    private Long workflowId;
    private Long taskId;
    private String reason;
    private int retryCount;
    private boolean finalFailure;

    public TaskFailedEvent() {
        super();
    }

    public TaskFailedEvent(String correlationId, Long workflowId, Long taskId, String reason,
                            int retryCount, boolean finalFailure) {
        super(correlationId);
        this.workflowId = workflowId;
        this.taskId = taskId;
        this.reason = reason;
        this.retryCount = retryCount;
        this.finalFailure = finalFailure;
    }

    public Long getWorkflowId() {
        return workflowId;
    }

    public void setWorkflowId(Long workflowId) {
        this.workflowId = workflowId;
    }

    public Long getTaskId() {
        return taskId;
    }

    public void setTaskId(Long taskId) {
        this.taskId = taskId;
    }

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }

    public int getRetryCount() {
        return retryCount;
    }

    public void setRetryCount(int retryCount) {
        this.retryCount = retryCount;
    }

    public boolean isFinalFailure() {
        return finalFailure;
    }

    public void setFinalFailure(boolean finalFailure) {
        this.finalFailure = finalFailure;
    }
}
