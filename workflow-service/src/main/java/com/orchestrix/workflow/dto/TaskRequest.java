package com.orchestrix.workflow.dto;

import jakarta.validation.constraints.NotBlank;

import java.util.List;

/**
 * A task inside a CreateWorkflowRequest. Dependencies are expressed by
 * referencing the "key" of other tasks in the SAME request (not database
 * ids, since those don't exist yet) -- keys just need to be unique within
 * the request.
 */
public class TaskRequest {

    @NotBlank
    private String key;

    @NotBlank
    private String name;

    private List<String> dependsOn = List.of();

    public String getKey() {
        return key;
    }

    public void setKey(String key) {
        this.key = key;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public List<String> getDependsOn() {
        return dependsOn;
    }

    public void setDependsOn(List<String> dependsOn) {
        this.dependsOn = dependsOn;
    }
}
