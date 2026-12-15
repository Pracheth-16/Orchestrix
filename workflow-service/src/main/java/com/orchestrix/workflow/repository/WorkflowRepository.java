package com.orchestrix.workflow.repository;

import com.orchestrix.workflow.domain.WorkflowEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface WorkflowRepository extends JpaRepository<WorkflowEntity, Long> {
    List<WorkflowEntity> findByOwnerUserId(Long ownerUserId);
}
