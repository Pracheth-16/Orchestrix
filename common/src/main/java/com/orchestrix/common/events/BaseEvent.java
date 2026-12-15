package com.orchestrix.common.events;

import java.io.Serializable;
import java.time.Instant;
import java.util.UUID;

/**
 * Common fields carried by every event on the bus. eventId gives each event
 * a unique identity (used by task-execution-service's idempotency check).
 * correlationId ties every event for a single workflow run together across
 * all four services' logs.
 */
public abstract class BaseEvent implements Serializable {

    private String eventId = UUID.randomUUID().toString();
    private String correlationId;
    private Instant occurredAt = Instant.now();

    protected BaseEvent() {
    }

    protected BaseEvent(String correlationId) {
        this.correlationId = correlationId;
    }

    public String getEventId() {
        return eventId;
    }

    public void setEventId(String eventId) {
        this.eventId = eventId;
    }

    public String getCorrelationId() {
        return correlationId;
    }

    public void setCorrelationId(String correlationId) {
        this.correlationId = correlationId;
    }

    public Instant getOccurredAt() {
        return occurredAt;
    }

    public void setOccurredAt(Instant occurredAt) {
        this.occurredAt = occurredAt;
    }
}
