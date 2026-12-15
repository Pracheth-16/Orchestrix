package com.orchestrix.common.events;

/** Published by workflow-service once every task in the DAG has completed successfully. */
public class WorkflowCompletedEvent extends BaseEvent {

    private Long workflowId;
    private String workflowName;
    private Long ownerUserId;

    public WorkflowCompletedEvent() {
        super();
    }

    public WorkflowCompletedEvent(String correlationId, Long workflowId, String workflowName, Long ownerUserId) {
        super(correlationId);
        this.workflowId = workflowId;
        this.workflowName = workflowName;
        this.ownerUserId = ownerUserId;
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
}
