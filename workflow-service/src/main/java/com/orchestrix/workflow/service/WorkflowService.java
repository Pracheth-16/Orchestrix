package com.orchestrix.workflow.service;

import com.orchestrix.common.events.TaskReadyEvent;
import com.orchestrix.common.events.WorkflowCompletedEvent;
import com.orchestrix.common.events.WorkflowFailedEvent;
import com.orchestrix.common.logging.CorrelationIdUtil;
import com.orchestrix.workflow.dag.DagUtil;
import com.orchestrix.workflow.domain.TaskEntity;
import com.orchestrix.workflow.domain.TaskStatus;
import com.orchestrix.workflow.domain.WorkflowEntity;
import com.orchestrix.workflow.domain.WorkflowStatus;
import com.orchestrix.workflow.dto.CreateWorkflowRequest;
import com.orchestrix.workflow.dto.TaskRequest;
import com.orchestrix.workflow.exception.InvalidWorkflowStateException;
import com.orchestrix.workflow.exception.WorkflowNotFoundException;
import com.orchestrix.workflow.messaging.WorkflowEventPublisher;
import com.orchestrix.workflow.repository.WorkflowRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Owns workflow CRUD, DAG validation at creation time, and the core
 * dependency-resolution loop: on submission it fires the initial ready
 * tasks; on every TaskCompletedEvent it recomputes newly-unblocked
 * downstream tasks and fires TaskReadyEvents for them, until the whole
 * workflow is done.
 */
@Service
@Transactional
public class WorkflowService {

    private static final Logger log = LoggerFactory.getLogger(WorkflowService.class);

    private final WorkflowRepository workflowRepository;
    private final WorkflowEventPublisher eventPublisher;

    public WorkflowService(WorkflowRepository workflowRepository, WorkflowEventPublisher eventPublisher) {
        this.workflowRepository = workflowRepository;
        this.eventPublisher = eventPublisher;
    }

    public WorkflowEntity createWorkflow(Long ownerUserId, CreateWorkflowRequest request) {
        WorkflowEntity workflow = new WorkflowEntity();
        workflow.setName(request.getName());
        workflow.setDescription(request.getDescription());
        workflow.setOwnerUserId(ownerUserId);
        workflow.setStatus(WorkflowStatus.DRAFT);

        // key (client-supplied, request-scoped) -> TaskEntity, so we can resolve dependsOn keys to entities.
        Map<String, TaskEntity> byKey = new LinkedHashMap<>();
        for (TaskRequest taskRequest : request.getTasks()) {
            if (byKey.containsKey(taskRequest.getKey())) {
                throw new InvalidWorkflowStateException("Duplicate task key in request: " + taskRequest.getKey());
            }
            TaskEntity task = new TaskEntity();
            task.setWorkflow(workflow);
            task.setName(taskRequest.getName());
            task.setStatus(TaskStatus.PENDING);
            byKey.put(taskRequest.getKey(), task);
            workflow.getTasks().add(task);
        }

        // Resolve dependsOn (keys) -> dependency task keys must exist in this same request.
        // We validate cycles using keys first (ids don't exist until persisted).
        Map<String, Set<String>> depsByKey = new LinkedHashMap<>();
        for (TaskRequest taskRequest : request.getTasks()) {
            for (String dep : taskRequest.getDependsOn()) {
                if (!byKey.containsKey(dep)) {
                    throw new InvalidWorkflowStateException(
                            "Task '" + taskRequest.getKey() + "' depends on unknown task key '" + dep + "'");
                }
            }
            depsByKey.put(taskRequest.getKey(), new HashSet<>(taskRequest.getDependsOn()));
        }

        // Cycle detection works over any consistent id space, so translate keys -> stable integer indices.
        Map<String, Long> keyToIndex = new HashMap<>();
        long idx = 0;
        for (String key : byKey.keySet()) {
            keyToIndex.put(key, idx++);
        }
        Map<Long, Set<Long>> depsByIndex = new HashMap<>();
        for (Map.Entry<String, Set<String>> entry : depsByKey.entrySet()) {
            Long fromIdx = keyToIndex.get(entry.getKey());
            Set<Long> toIdx = entry.getValue().stream().map(keyToIndex::get).collect(Collectors.toSet());
            depsByIndex.put(fromIdx, toIdx);
        }

        // Throws CycleDetectedException (mapped to 400 by GlobalExceptionHandler) if the graph is invalid.
        DagUtil.validateNoCycles(depsByIndex);

        // Cycle check passed -- persist the workflow (cascades to tasks) so tasks get real ids,
        // then translate each task's key-based dependsOn into real TaskEntity ids.
        WorkflowEntity saved = workflowRepository.save(workflow);

        for (Map.Entry<String, TaskEntity> entry : byKey.entrySet()) {
            String key = entry.getKey();
            TaskEntity task = entry.getValue();
            Set<Long> dependencyIds = depsByKey.get(key).stream()
                    .map(depKey -> byKey.get(depKey).getId())
                    .collect(Collectors.toSet());
            task.setDependsOn(dependencyIds);
        }

        return workflowRepository.save(saved);
    }

    public WorkflowEntity getWorkflow(Long workflowId) {
        return workflowRepository.findById(workflowId)
                .orElseThrow(() -> new WorkflowNotFoundException(workflowId));
    }

    /**
     * Submits a DRAFT workflow for execution: assigns a fresh correlation id
     * for this run, computes the initial ready set (tasks with zero
     * dependencies), marks them READY, and publishes a TaskReadyEvent for
     * each -- this is what kicks off the whole asynchronous pipeline.
     */
    public WorkflowEntity submitWorkflow(Long workflowId, Long requestingUserId) {
        WorkflowEntity workflow = getWorkflow(workflowId);
        if (!workflow.getOwnerUserId().equals(requestingUserId)) {
            throw new InvalidWorkflowStateException("Workflow does not belong to the requesting user");
        }
        if (workflow.getStatus() != WorkflowStatus.DRAFT) {
            throw new InvalidWorkflowStateException("Only DRAFT workflows can be submitted, current status: " + workflow.getStatus());
        }

        String correlationId = CorrelationIdUtil.getCorrelationId() != null
                ? CorrelationIdUtil.getCorrelationId()
                : CorrelationIdUtil.generate();
        workflow.setCorrelationId(correlationId);
        workflow.setStatus(WorkflowStatus.RUNNING);
        workflow.setSubmittedAt(Instant.now());

        Map<Long, Set<Long>> deps = dependencyMap(workflow);
        Set<Long> ready = DagUtil.computeInitialReadyTasks(deps);

        log.info("Submitting workflow id={} name='{}' correlationId={} initialReadyTasks={}",
                workflow.getId(), workflow.getName(), correlationId, ready);

        markReadyAndPublish(workflow, ready, 1);

        return workflowRepository.save(workflow);
    }

    /**
     * Handles a TaskCompletedEvent from task-execution-service: marks the
     * task done, recomputes newly-unblocked downstream tasks, publishes
     * TaskReadyEvents for them, and if the whole DAG is now complete marks
     * the workflow COMPLETED and publishes WorkflowCompletedEvent.
     */
    public void handleTaskCompleted(Long workflowId, Long taskId) {
        WorkflowEntity workflow = getWorkflow(workflowId);
        TaskEntity task = findTask(workflow, taskId);

        if (task.getStatus() == TaskStatus.COMPLETED) {
            log.info("Task {} on workflow {} already COMPLETED, ignoring duplicate TaskCompletedEvent", taskId, workflowId);
            return; // idempotent no-op on duplicate delivery
        }

        task.setStatus(TaskStatus.COMPLETED);

        Map<Long, Set<Long>> deps = dependencyMap(workflow);
        Set<Long> completedIds = workflow.getTasks().stream()
                .filter(t -> t.getStatus() == TaskStatus.COMPLETED)
                .map(TaskEntity::getId)
                .collect(Collectors.toSet());
        Set<Long> alreadyReadyOrDone = workflow.getTasks().stream()
                .filter(t -> t.getStatus() != TaskStatus.PENDING)
                .map(TaskEntity::getId)
                .collect(Collectors.toSet());

        Set<Long> newlyUnblocked = DagUtil.computeNewlyUnblockedTasks(deps, completedIds, alreadyReadyOrDone);

        log.info("Task {} completed on workflow {}; newly unblocked tasks: {}", taskId, workflowId, newlyUnblocked);

        markReadyAndPublish(workflow, newlyUnblocked, 1);

        if (DagUtil.isWorkflowComplete(deps, completedIds)) {
            workflow.setStatus(WorkflowStatus.COMPLETED);
            workflow.setCompletedAt(Instant.now());
            log.info("Workflow {} COMPLETED (all {} tasks done)", workflowId, deps.size());
            eventPublisher.publishWorkflowCompleted(new WorkflowCompletedEvent(
                    workflow.getCorrelationId(), workflow.getId(), workflow.getName(), workflow.getOwnerUserId()));
        }

        workflowRepository.save(workflow);
    }

    /** Handles a final (retries-exhausted) TaskFailedEvent: fails the task and the whole workflow. */
    public void handleTaskFailedFinal(Long workflowId, Long taskId, String reason) {
        WorkflowEntity workflow = getWorkflow(workflowId);
        TaskEntity task = findTask(workflow, taskId);

        if (workflow.getStatus() == WorkflowStatus.FAILED) {
            log.info("Workflow {} already FAILED, ignoring duplicate TaskFailedEvent for task {}", workflowId, taskId);
            return;
        }

        task.setStatus(TaskStatus.FAILED);
        workflow.setStatus(WorkflowStatus.FAILED);
        workflow.setCompletedAt(Instant.now());

        log.warn("Workflow {} FAILED: task {} exhausted retries, reason={}", workflowId, taskId, reason);

        eventPublisher.publishWorkflowFailed(new WorkflowFailedEvent(
                workflow.getCorrelationId(), workflow.getId(), workflow.getName(), workflow.getOwnerUserId(),
                taskId, reason));

        workflowRepository.save(workflow);
    }

    private void markReadyAndPublish(WorkflowEntity workflow, Set<Long> taskIds, int attempt) {
        for (Long taskId : taskIds) {
            TaskEntity task = findTask(workflow, taskId);
            task.setStatus(TaskStatus.READY);
            task.setAttemptCount(task.getAttemptCount() + 1);
            eventPublisher.publishTaskReady(new TaskReadyEvent(
                    workflow.getCorrelationId(), workflow.getId(), task.getId(), task.getName(), attempt));
        }
    }

    private TaskEntity findTask(WorkflowEntity workflow, Long taskId) {
        return workflow.getTasks().stream()
                .filter(t -> t.getId().equals(taskId))
                .findFirst()
                .orElseThrow(() -> new InvalidWorkflowStateException("Task " + taskId + " not found in workflow " + workflow.getId()));
    }

    private Map<Long, Set<Long>> dependencyMap(WorkflowEntity workflow) {
        Map<Long, Set<Long>> deps = new LinkedHashMap<>();
        for (TaskEntity task : workflow.getTasks()) {
            deps.put(task.getId(), task.getDependsOn());
        }
        return deps;
    }
}
