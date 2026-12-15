package com.orchestrix.taskexecution.executor;

/** Everything a TaskExecutor needs to know to run one task, independent of how it arrived (event, API, etc). */
public class TaskExecutionContext {

    private final Long workflowId;
    private final Long taskId;
    private final String taskName;
    private final String correlationId;
    private final int attempt;

    public TaskExecutionContext(Long workflowId, Long taskId, String taskName, String correlationId, int attempt) {
        this.workflowId = workflowId;
        this.taskId = taskId;
        this.taskName = taskName;
        this.correlationId = correlationId;
        this.attempt = attempt;
    }

    public Long getWorkflowId() {
        return workflowId;
    }

    public Long getTaskId() {
        return taskId;
    }

    public String getTaskName() {
        return taskName;
    }

    public String getCorrelationId() {
        return correlationId;
    }

    public int getAttempt() {
        return attempt;
    }
}
