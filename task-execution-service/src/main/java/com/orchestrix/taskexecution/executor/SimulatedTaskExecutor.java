package com.orchestrix.taskexecution.executor;

import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

import java.util.Map;

/**
 * Default TaskExecutor: simulates "doing the work" with a configurable
 * delay, then makes a mock synchronous HTTP call to a stand-in downstream
 * dependency (wrapped in a Resilience4j circuit breaker so a failing/slow
 * downstream doesn't cascade into task-execution-service piling up
 * threads/latency). Task names containing "fail" (case-insensitive) are
 * treated as deterministically-failing tasks -- handy for demoing the
 * retry/backoff/DLQ path end to end without relying on randomness.
 */
@Component
public class SimulatedTaskExecutor implements TaskExecutor {

    private static final Logger log = LoggerFactory.getLogger(SimulatedTaskExecutor.class);

    private final RestTemplate restTemplate;

    @Value("${execution.simulated.delay-ms:800}")
    private long simulatedDelayMs;

    @Value("${execution.mock-external.base-url:http://localhost:8083}")
    private String mockExternalBaseUrl;

    public SimulatedTaskExecutor(RestTemplate restTemplate) {
        this.restTemplate = restTemplate;
    }

    @Override
    public TaskExecutionResult execute(TaskExecutionContext context) {
        long start = System.currentTimeMillis();
        log.info("Executing task '{}' (taskId={}, workflowId={}, attempt={})",
                context.getTaskName(), context.getTaskId(), context.getWorkflowId(), context.getAttempt());

        simulateWork();

        try {
            callMockExternalService();
        } catch (Exception e) {
            long duration = System.currentTimeMillis() - start;
            throw new TaskExecutionException("Downstream call failed for task '" + context.getTaskName() + "': " + e.getMessage(), e);
        }

        if (context.getTaskName() != null && context.getTaskName().toLowerCase().contains("fail")) {
            throw new TaskExecutionException("Task '" + context.getTaskName() + "' is configured to fail (name contains 'fail')");
        }

        long duration = System.currentTimeMillis() - start;
        log.info("Task '{}' completed successfully in {}ms", context.getTaskName(), duration);
        return TaskExecutionResult.success(duration);
    }

    private void simulateWork() {
        try {
            Thread.sleep(simulatedDelayMs);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new TaskExecutionException("Interrupted while simulating task work", e);
        }
    }

    @SuppressWarnings("unchecked")
    @CircuitBreaker(name = "mockExternalService", fallbackMethod = "mockExternalServiceFallback")
    public Map<String, Object> callMockExternalService() {
        return restTemplate.getForObject(mockExternalBaseUrl + "/internal/mock-external-call", Map.class);
    }

    /**
     * Resilience4j fallback: invoked either when the circuit is OPEN (calls
     * short-circuited without hitting the network) or when the wrapped call
     * throws. Re-throwing here means task-execution-service still records
     * this task as failed (feeding the same retry/backoff path), but WITHOUT
     * waiting on a slow/dead downstream for every single attempt.
     */
    private Map<String, Object> mockExternalServiceFallback(Throwable t) {
        log.warn("Circuit breaker fallback triggered for mock external service call: {}", t.toString());
        throw new TaskExecutionException("Mock external service unavailable (circuit breaker): " + t.getMessage(),
                t instanceof RestClientException ? t : null);
    }
}
