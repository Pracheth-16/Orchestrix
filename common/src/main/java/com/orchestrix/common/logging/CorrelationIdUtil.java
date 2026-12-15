package com.orchestrix.common.logging;

import org.slf4j.MDC;

import java.util.UUID;

/**
 * Puts a correlation id into SLF4J's MDC so every log line emitted while
 * handling a request (or an event) is automatically tagged with it, in any
 * service. Configure the log pattern with %X{correlationId} to see it.
 *
 * For async event processing (RabbitMQ listeners), each event DTO carries its
 * own correlationId field (see {@link com.orchestrix.common.events.BaseEvent})
 * which the listener copies into the MDC via {@link #setCorrelationId(String)}
 * before processing, so a single workflow run can be grep'd across every
 * service's logs by correlation id.
 */
public final class CorrelationIdUtil {

    public static final String HEADER_NAME = "X-Correlation-Id";
    public static final String MDC_KEY = "correlationId";

    private CorrelationIdUtil() {
    }

    public static String getCorrelationId() {
        return MDC.get(MDC_KEY);
    }

    public static void setCorrelationId(String correlationId) {
        MDC.put(MDC_KEY, (correlationId == null || correlationId.isBlank())
                ? generate()
                : correlationId);
    }

    public static String generate() {
        return UUID.randomUUID().toString();
    }

    public static void clear() {
        MDC.remove(MDC_KEY);
    }
}
