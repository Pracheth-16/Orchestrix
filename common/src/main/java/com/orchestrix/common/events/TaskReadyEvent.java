package com.orchestrix.common.events;

/**
 * Published by workflow-service when a task has no unmet dependencies
 * (either at workflow submission time, or because its last upstream
 * dependency just completed). Consumed by task-execution-service.
 */
public class TaskReadyEvent extends BaseEvent {

    private Long workflowId;
    private Long taskId;
    private String taskName;
    /** Idempotency key = workflowId + ":" + taskId + ":" + attempt, used by task-execution-service to dedupe redelivery. */
    private String idempotencyKey;
    private int attempt = 1;

    public TaskReadyEvent() {
        super();
    }

    public TaskReadyEvent(String correlationId, Long workflowId, Long taskId, String taskName, int attempt) {
        super(correlationId);
        this.workflowId = workflowId;
        this.taskId = taskId;
        this.taskName = taskName;
        this.attempt = attempt;
        this.idempotencyKey = workflowId + ":" + taskId + ":" + attempt;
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

    public String getTaskName() {
        return taskName;
    }

    public void setTaskName(String taskName) {
        this.taskName = taskName;
    }

    public String getIdempotencyKey() {
        return idempotencyKey;
    }

    public void setIdempotencyKey(String idempotencyKey) {
        this.idempotencyKey = idempotencyKey;
    }

    public int getAttempt() {
        return attempt;
    }

    public void setAttempt(int attempt) {
        this.attempt = attempt;
    }
}
