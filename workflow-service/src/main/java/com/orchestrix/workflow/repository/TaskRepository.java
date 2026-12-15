package com.orchestrix.workflow.repository;

import com.orchestrix.workflow.domain.TaskEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface TaskRepository extends JpaRepository<TaskEntity, Long> {
    List<TaskEntity> findByWorkflowId(Long workflowId);
}
