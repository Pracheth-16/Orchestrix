package com.orchestrix.common.events;

/** Published by workflow-service when a task's failure is final (retries exhausted), failing the whole workflow. */
public class WorkflowFailedEvent extends BaseEvent {

    private Long workflowId;
    private String workflowName;
    private Long ownerUserId;
    private Long failedTaskId;
    private String reason;

    public WorkflowFailedEvent() {
        super();
    }

    public WorkflowFailedEvent(String correlationId, Long workflowId, String workflowName, Long ownerUserId,
                                Long failedTaskId, String reason) {
        super(correlationId);
        this.workflowId = workflowId;
        this.workflowName = workflowName;
        this.ownerUserId = ownerUserId;
        this.failedTaskId = failedTaskId;
        this.reason = reason;
    }

    public Long getWorkflowId() {
        return workflowId;
    }

    public void setWorkflowId(Long workflowId) {
        this.workflowId = workflowId;
    }

    public String getWorkflowName() {
        return workflowName;
    }

    public void setWorkflowName(String workflowName) {
        this.workflowName = workflowName;
    }

    public Long getOwnerUserId() {
        return ownerUserId;
    }

    public void setOwnerUserId(Long ownerUserId) {
        this.ownerUserId = ownerUserId;
    }

    public Long getFailedTaskId() {
        return failedTaskId;
    }

    public void setFailedTaskId(Long failedTaskId) {
        this.failedTaskId = failedTaskId;
    }

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }
}
