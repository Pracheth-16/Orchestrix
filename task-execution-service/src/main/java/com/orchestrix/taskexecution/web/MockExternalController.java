package com.orchestrix.taskexecution.web;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Stands in for a real downstream dependency a task might call (a webhook,
 * a partner API, etc). SimulatedTaskExecutor calls this endpoint through a
 * Resilience4j circuit breaker so that if this "external service" starts
 * failing/timing out, task-execution-service stops hammering it instead of
 * piling up latency on every task.
 */
@RestController
public class MockExternalController {

    @Value("${execution.mock-external.failure-rate:0.0}")
    private double failureRate;

    @GetMapping("/internal/mock-external-call")
    public ResponseEntity<Map<String, Object>> call() {
        if (ThreadLocalRandom.current().nextDouble() < failureRate) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                    .body(Map.of("status", "error", "message", "simulated downstream failure"));
        }
        return ResponseEntity.ok(Map.of("status", "ok"));
    }
}
