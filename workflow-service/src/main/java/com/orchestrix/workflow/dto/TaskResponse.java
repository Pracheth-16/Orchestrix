package com.orchestrix.workflow.dto;

import com.orchestrix.workflow.domain.TaskEntity;

import java.util.Set;

public class TaskResponse {
    private Long id;
    private String name;
    private String status;
    private Set<Long> dependsOn;

    public static TaskResponse from(TaskEntity entity) {
        TaskResponse r = new TaskResponse();
        r.id = entity.getId();
        r.name = entity.getName();
        r.status = entity.getStatus().name();
        r.dependsOn = entity.getDependsOn();
        return r;
    }

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getStatus() {
        return status;
    }

    public Set<Long> getDependsOn() {
        return dependsOn;
    }
}
