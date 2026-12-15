package com.orchestrix.taskexecution.idempotency;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

/**
 * One row per idempotency key (workflowId:taskId:attempt). The row's
 * presence -- guarded by the primary key being the idempotency key itself --
 * is what makes "receive the same TaskReadyEvent twice" safe: the second
 * delivery's INSERT fails with a unique/primary-key violation, so
 * task-execution-service knows not to execute the task again.
 */
@Entity
@Table(name = "idempotency_records")
public class IdempotencyRecord {

    @Id
    @Column(name = "idempotency_key")
    private String idempotencyKey;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private IdempotencyStatus status;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    protected IdempotencyRecord() {
    }

    public IdempotencyRecord(String idempotencyKey, IdempotencyStatus status) {
        this.idempotencyKey = idempotencyKey;
        this.status = status;
    }

    public String getIdempotencyKey() {
        return idempotencyKey;
    }

    public IdempotencyStatus getStatus() {
        return status;
    }

    public void setStatus(IdempotencyStatus status) {
        this.status = status;
        this.updatedAt = Instant.now();
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
