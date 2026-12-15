package com.orchestrix.workflow.dag;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests the core dependency-resolution loop: given a DAG and a set of
 * completed tasks, correctly identify which tasks are newly unblocked.
 * This is the logic workflow-service runs every time a TaskCompletedEvent
 * arrives.
 */
class DagUtilDependencyResolutionTest {

    @Test
    void initialReadyTasksAreThoseWithNoDependencies() {
        Map<Long, Set<Long>> deps = Map.of(
                1L, Set.of(),
                2L, Set.of(),
                3L, Set.of(1L, 2L)
        );

        Set<Long> ready = DagUtil.computeInitialReadyTasks(deps);

        assertEquals(Set.of(1L, 2L), ready);
    }

    @Test
    void diamondDependency_downstreamTaskUnblocksOnlyAfterBothParentsComplete() {
        // A(1) -> B(2), A(1) -> C(3), B(2)+C(3) -> D(4)
        Map<Long, Set<Long>> deps = Map.of(
                1L, Set.of(),
                2L, Set.of(1L),
                3L, Set.of(1L),
                4L, Set.of(2L, 3L)
        );

        // Step 1: A completes -> B and C become ready, D does not.
        Set<Long> completed = new HashSet<>(Set.of(1L));
        Set<Long> alreadyReadyOrCompleted = new HashSet<>(Set.of(1L));
        Set<Long> unblocked = DagUtil.computeNewlyUnblockedTasks(deps, completed, alreadyReadyOrCompleted);
        assertEquals(Set.of(2L, 3L), unblocked);
        alreadyReadyOrCompleted.addAll(unblocked);

        // Step 2: only B completes -> D should NOT be unblocked yet (C still pending).
        completed.add(2L);
        unblocked = DagUtil.computeNewlyUnblockedTasks(deps, completed, alreadyReadyOrCompleted);
        assertTrue(unblocked.isEmpty(), "D must not unblock until both B and C are complete");

        // Step 3: C also completes -> D is now unblocked.
        completed.add(3L);
        unblocked = DagUtil.computeNewlyUnblockedTasks(deps, completed, alreadyReadyOrCompleted);
        assertEquals(Set.of(4L), unblocked);
        alreadyReadyOrCompleted.addAll(unblocked);

        assertFalse(DagUtil.isWorkflowComplete(deps, completed));
        completed.add(4L);
        assertTrue(DagUtil.isWorkflowComplete(deps, completed));
    }

    @Test
    void alreadyReadyTasksAreNotReReturnedAsNewlyUnblocked() {
        Map<Long, Set<Long>> deps = Map.of(
                1L, Set.of(),
                2L, Set.of(1L)
        );

        Set<Long> completed = Set.of(1L);
        // Task 2 was already made ready previously.
        Set<Long> alreadyReady = Set.of(1L, 2L);

        Set<Long> unblocked = DagUtil.computeNewlyUnblockedTasks(deps, completed, alreadyReady);

        assertTrue(unblocked.isEmpty());
    }

    @Test
    void independentBranchesUnblockIndependently() {
        // Two unrelated chains: 1->2 and 3->4
        Map<Long, Set<Long>> deps = Map.of(
                1L, Set.of(),
                2L, Set.of(1L),
                3L, Set.of(),
                4L, Set.of(3L)
        );

        Set<Long> completed = new HashSet<>(Set.of(1L));
        Set<Long> alreadyReady = new HashSet<>(Set.of(1L, 3L)); // both roots started at submission

        Set<Long> unblocked = DagUtil.computeNewlyUnblockedTasks(deps, completed, alreadyReady);

        // Only task 2 unblocks; task 4's dependency (3) hasn't completed yet.
        assertEquals(Set.of(2L), unblocked);
    }

    @Test
    void fanInTaskRequiresAllDependenciesNotJustOne() {
        Map<Long, Set<Long>> deps = Map.of(
                1L, Set.of(),
                2L, Set.of(),
                3L, Set.of(),
                4L, Set.of(1L, 2L, 3L)
        );

        Set<Long> completed = new HashSet<>(Set.of(1L, 2L));
        Set<Long> alreadyReady = new HashSet<>(Set.of(1L, 2L, 3L));

        Set<Long> unblocked = DagUtil.computeNewlyUnblockedTasks(deps, completed, alreadyReady);
        assertTrue(unblocked.isEmpty(), "task 4 needs all three deps, only two are complete");

        completed.add(3L);
        unblocked = DagUtil.computeNewlyUnblockedTasks(deps, completed, alreadyReady);
        assertEquals(Set.of(4L), unblocked);
    }
}
