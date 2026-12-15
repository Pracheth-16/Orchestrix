package com.orchestrix.taskexecution.executor;

/** Thrown by a TaskExecutor when a task's work fails. Caught by the listener's retry/backoff loop. */
public class TaskExecutionException extends RuntimeException {
    public TaskExecutionException(String message) {
        super(message);
    }

    public TaskExecutionException(String message, Throwable cause) {
        super(message, cause);
    }
}
