package com.orchestrix.workflow.web;

import com.orchestrix.workflow.domain.WorkflowEntity;
import com.orchestrix.workflow.dto.CreateWorkflowRequest;
import com.orchestrix.workflow.dto.WorkflowResponse;
import com.orchestrix.workflow.repository.WorkflowRepository;
import com.orchestrix.workflow.service.WorkflowService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/workflows")
public class WorkflowController {

    private final WorkflowService workflowService;
    private final WorkflowRepository workflowRepository;

    public WorkflowController(WorkflowService workflowService, WorkflowRepository workflowRepository) {
        this.workflowService = workflowService;
        this.workflowRepository = workflowRepository;
    }

    @PostMapping
    public ResponseEntity<WorkflowResponse> create(Authentication auth, @Valid @RequestBody CreateWorkflowRequest request) {
        Long userId = currentUserId(auth);
        WorkflowEntity created = workflowService.createWorkflow(userId, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(WorkflowResponse.from(created));
    }

    @GetMapping("/{id}")
    public ResponseEntity<WorkflowResponse> get(@PathVariable Long id) {
        return ResponseEntity.ok(WorkflowResponse.from(workflowService.getWorkflow(id)));
    }

    @GetMapping
    public ResponseEntity<List<WorkflowResponse>> listMine(Authentication auth) {
        Long userId = currentUserId(auth);
        List<WorkflowResponse> workflows = workflowRepository.findByOwnerUserId(userId).stream()
                .map(WorkflowResponse::from)
                .collect(Collectors.toList());
        return ResponseEntity.ok(workflows);
    }

    @PostMapping("/{id}/submit")
    public ResponseEntity<WorkflowResponse> submit(Authentication auth, @PathVariable Long id) {
        Long userId = currentUserId(auth);
        WorkflowEntity submitted = workflowService.submitWorkflow(id, userId);
        return ResponseEntity.ok(WorkflowResponse.from(submitted));
    }

    private Long currentUserId(Authentication auth) {
        return (Long) auth.getPrincipal();
    }
}
