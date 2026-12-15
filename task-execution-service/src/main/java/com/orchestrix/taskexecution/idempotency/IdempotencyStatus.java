package com.orchestrix.taskexecution.idempotency;

public enum IdempotencyStatus {
    PROCESSING,
    PROCESSED,
    FAILED
}
