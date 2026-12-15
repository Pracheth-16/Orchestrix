package com.orchestrix.workflow.dag;

import java.util.List;

/** Thrown when a workflow's task dependency graph contains a cycle and therefore cannot be executed. */
public class CycleDetectedException extends RuntimeException {

    private final List<Long> cyclePath;

    public CycleDetectedException(List<Long> cyclePath) {
        super("Cycle detected in task dependency graph: " + cyclePath);
        this.cyclePath = cyclePath;
    }

    public List<Long> getCyclePath() {
        return cyclePath;
    }
}
