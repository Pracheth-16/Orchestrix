package com.orchestrix.taskexecution.executor;

public class TaskExecutionResult {

    private final boolean success;
    private final long durationMs;
    private final String message;

    private TaskExecutionResult(boolean success, long durationMs, String message) {
        this.success = success;
        this.durationMs = durationMs;
        this.message = message;
    }

    public static TaskExecutionResult success(long durationMs) {
        return new TaskExecutionResult(true, durationMs, "OK");
    }

    public static TaskExecutionResult failure(long durationMs, String message) {
        return new TaskExecutionResult(false, durationMs, message);
    }

    public boolean isSuccess() {
        return success;
    }

    public long getDurationMs() {
        return durationMs;
    }

    public String getMessage() {
        return message;
    }
}
