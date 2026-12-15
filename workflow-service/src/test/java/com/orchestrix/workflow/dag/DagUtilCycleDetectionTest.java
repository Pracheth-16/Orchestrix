package com.orchestrix.workflow.dag;

import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DagUtilCycleDetectionTest {

    @Test
    void linearChainHasNoCycle() {
        // 1 <- 2 <- 3  (3 depends on 2, 2 depends on 1, 1 depends on nothing)
        Map<Long, Set<Long>> deps = Map.of(
                1L, Set.of(),
                2L, Set.of(1L),
                3L, Set.of(2L)
        );

        assertDoesNotThrow(() -> DagUtil.validateNoCycles(deps));
        assertFalse(DagUtil.hasCycle(deps));
    }

    @Test
    void diamondDependencyHasNoCycle() {
        // A has no deps; B and C depend on A; D depends on B and C.
        Map<Long, Set<Long>> deps = Map.of(
                1L, Set.of(),
                2L, Set.of(1L),
                3L, Set.of(1L),
                4L, Set.of(2L, 3L)
        );

        assertFalse(DagUtil.hasCycle(deps));
    }

    @Test
    void directCycleIsDetected() {
        // 1 depends on 2, 2 depends on 1
        Map<Long, Set<Long>> deps = Map.of(
                1L, Set.of(2L),
                2L, Set.of(1L)
        );

        assertTrue(DagUtil.hasCycle(deps));
        CycleDetectedException ex = assertThrows(CycleDetectedException.class, () -> DagUtil.validateNoCycles(deps));
        assertTrue(ex.getCyclePath().size() >= 2);
    }

    @Test
    void selfLoopIsDetected() {
        // Task 1 depends on itself.
        Map<Long, Set<Long>> deps = Map.of(1L, Set.of(1L));

        assertTrue(DagUtil.hasCycle(deps));
    }

    @Test
    void indirectCycleThroughThreeNodesIsDetected() {
        // 1 -> 2 -> 3 -> 1
        Map<Long, Set<Long>> deps = Map.of(
                1L, Set.of(3L),
                2L, Set.of(1L),
                3L, Set.of(2L)
        );

        assertTrue(DagUtil.hasCycle(deps));
    }

    @Test
    void cycleInOneBranchOfLargerGraphIsStillDetected() {
        // 5 is a clean root; 1,2,3 form a cycle unrelated to 5.
        Map<Long, Set<Long>> deps = Map.of(
                5L, Set.of(),
                1L, Set.of(2L),
                2L, Set.of(3L),
                3L, Set.of(1L)
        );

        assertTrue(DagUtil.hasCycle(deps));
    }

    @Test
    void topologicalOrderRespectsDependencies() {
        Map<Long, Set<Long>> deps = Map.of(
                1L, Set.of(),
                2L, Set.of(1L),
                3L, Set.of(1L),
                4L, Set.of(2L, 3L)
        );

        var order = DagUtil.topologicalOrder(deps);
        assertTrue(order.indexOf(1L) < order.indexOf(2L));
        assertTrue(order.indexOf(1L) < order.indexOf(3L));
        assertTrue(order.indexOf(2L) < order.indexOf(4L));
        assertTrue(order.indexOf(3L) < order.indexOf(4L));
    }

    @Test
    void topologicalOrderThrowsOnCycle() {
        Map<Long, Set<Long>> deps = Map.of(
                1L, Set.of(2L),
                2L, Set.of(1L)
        );

        assertThrows(CycleDetectedException.class, () -> DagUtil.topologicalOrder(deps));
    }
}
