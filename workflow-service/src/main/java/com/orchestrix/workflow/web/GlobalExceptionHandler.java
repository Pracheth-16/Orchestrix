package com.orchestrix.workflow.web;

import com.orchestrix.workflow.dag.CycleDetectedException;
import com.orchestrix.workflow.exception.InvalidWorkflowStateException;
import com.orchestrix.workflow.exception.WorkflowNotFoundException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.time.Instant;
import java.util.Map;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(CycleDetectedException.class)
    public ResponseEntity<Map<String, Object>> handleCycle(CycleDetectedException e) {
        return error(HttpStatus.BAD_REQUEST, "CYCLE_DETECTED", e.getMessage());
    }

    @ExceptionHandler(WorkflowNotFoundException.class)
    public ResponseEntity<Map<String, Object>> handleNotFound(WorkflowNotFoundException e) {
        return error(HttpStatus.NOT_FOUND, "WORKFLOW_NOT_FOUND", e.getMessage());
    }

    @ExceptionHandler(InvalidWorkflowStateException.class)
    public ResponseEntity<Map<String, Object>> handleInvalidState(InvalidWorkflowStateException e) {
        return error(HttpStatus.BAD_REQUEST, "INVALID_WORKFLOW_STATE", e.getMessage());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, Object>> handleValidation(MethodArgumentNotValidException e) {
        return error(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", e.getMessage());
    }

    private ResponseEntity<Map<String, Object>> error(HttpStatus status, String code, String message) {
        return ResponseEntity.status(status).body(Map.of(
                "timestamp", Instant.now().toString(),
                "status", status.value(),
                "code", code,
                "message", message
        ));
    }
}
