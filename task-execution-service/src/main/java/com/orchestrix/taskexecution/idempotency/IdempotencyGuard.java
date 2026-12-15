package com.orchestrix.taskexecution.idempotency;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Makes task-execution-service safe to receive the same TaskReadyEvent
 * twice. {@link #tryClaim} attempts to INSERT a row keyed by the event's
 * idempotency key in its OWN transaction (REQUIRES_NEW) so the claim is
 * durable even if the caller's outer transaction later rolls back; a
 * duplicate delivery hits a primary-key violation and tryClaim returns
 * false, telling the listener to skip execution entirely.
 */
@Component
public class IdempotencyGuard {

    private static final Logger log = LoggerFactory.getLogger(IdempotencyGuard.class);

    private final IdempotencyRepository repository;

    public IdempotencyGuard(IdempotencyRepository repository) {
        this.repository = repository;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public boolean tryClaim(String idempotencyKey) {
        if (repository.existsById(idempotencyKey)) {
            log.info("Idempotency key '{}' already claimed, skipping duplicate delivery", idempotencyKey);
            return false;
        }
        try {
            repository.saveAndFlush(new IdempotencyRecord(idempotencyKey, IdempotencyStatus.PROCESSING));
            return true;
        } catch (DataIntegrityViolationException e) {
            // Lost a race with another concurrent delivery of the same event -- also a duplicate.
            log.info("Idempotency key '{}' claimed concurrently by another consumer, skipping", idempotencyKey);
            return false;
        }
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void markProcessed(String idempotencyKey) {
        repository.findById(idempotencyKey).ifPresent(record -> {
            record.setStatus(IdempotencyStatus.PROCESSED);
            repository.save(record);
        });
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void markFailed(String idempotencyKey) {
        repository.findById(idempotencyKey).ifPresent(record -> {
            record.setStatus(IdempotencyStatus.FAILED);
            repository.save(record);
        });
    }
}
