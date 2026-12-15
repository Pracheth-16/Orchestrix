package com.orchestrix.common.events;

/**
 * Published by task-execution-service after a task's simulated work finishes
 * successfully. Consumed by workflow-service, which marks the task done and
 * recomputes which downstream tasks are newly unblocked.
 */
public class TaskCompletedEvent extends BaseEvent {

    private Long workflowId;
    private Long taskId;
    private long durationMs;

    public TaskCompletedEvent() {
        super();
    }

    public TaskCompletedEvent(String correlationId, Long workflowId, Long taskId, long durationMs) {
        super(correlationId);
        this.workflowId = workflowId;
        this.taskId = taskId;
        this.durationMs = durationMs;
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

    public long getDurationMs() {
        return durationMs;
    }

    public void setDurationMs(long durationMs) {
        this.durationMs = durationMs;
    }
}
