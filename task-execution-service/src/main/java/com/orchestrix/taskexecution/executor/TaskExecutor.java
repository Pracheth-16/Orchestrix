package com.orchestrix.taskexecution.executor;

/**
 * Abstraction over "how a task's work actually gets done". This build ships
 * a single implementation, {@link SimulatedTaskExecutor} (a configurable
 * delay plus a mock HTTP call), but real task types -- calling a customer
 * webhook, running a batch job, invoking another microservice -- can be
 * plugged in later simply by providing another TaskExecutor implementation
 * and selecting it (e.g. by task type/name) in the listener.
 */
public interface TaskExecutor {
    TaskExecutionResult execute(TaskExecutionContext context) throws TaskExecutionException;
}
