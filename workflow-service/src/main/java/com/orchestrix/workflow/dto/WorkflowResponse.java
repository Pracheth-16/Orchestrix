package com.orchestrix.workflow.dto;

import com.orchestrix.workflow.domain.WorkflowEntity;

import java.util.List;
import java.util.stream.Collectors;

public class WorkflowResponse {
    private Long id;
    private String name;
    private String description;
    private String status;
    private String correlationId;
    private List<TaskResponse> tasks;

    public static WorkflowResponse from(WorkflowEntity entity) {
        WorkflowResponse r = new WorkflowResponse();
        r.id = entity.getId();
        r.name = entity.getName();
        r.description = entity.getDescription();
        r.status = entity.getStatus().name();
        r.correlationId = entity.getCorrelationId();
        r.tasks = entity.getTasks().stream().map(TaskResponse::from).collect(Collectors.toList());
        return r;
    }

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getDescription() {
        return description;
    }

    public String getStatus() {
        return status;
    }

    public String getCorrelationId() {
        return correlationId;
    }

    public List<TaskResponse> getTasks() {
        return tasks;
    }
}
