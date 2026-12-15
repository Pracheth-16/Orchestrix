package com.orchestrix.workflow.dag;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Pure, framework-free DAG algorithms shared by workflow-service:
 *  - cycle detection (DFS with a visiting/visited coloring scheme)
 *  - topological ordering (Kahn's algorithm, in-degree counting)
 *  - "ready task" / dependency-resolution computation, i.e. given the full
 *    dependency graph and the set of tasks already completed, which tasks
 *    have every dependency satisfied and are therefore newly unblocked.
 *
 * The graph is represented as taskId -> set of taskIds it depends on
 * (its prerequisites). All methods treat the map as read-only.
 */
public final class DagUtil {

    private enum Color { WHITE, GRAY, BLACK }

    private DagUtil() {
    }

    /**
     * Detects cycles via classic DFS 3-coloring: WHITE = unvisited,
     * GRAY = on the current recursion stack (being explored),
     * BLACK = fully explored. Encountering a GRAY node again means we've
     * found a back-edge, i.e. a cycle.
     *
     * @throws CycleDetectedException if any cycle exists, including a
     *         self-loop (a task depending on itself).
     */
    public static void validateNoCycles(Map<Long, Set<Long>> dependencies) {
        Map<Long, Color> colors = new HashMap<>();
        for (Long node : dependencies.keySet()) {
            colors.put(node, Color.WHITE);
        }

        for (Long node : dependencies.keySet()) {
            if (colors.get(node) == Color.WHITE) {
                List<Long> path = new ArrayList<>();
                dfsDetectCycle(node, dependencies, colors, path);
            }
        }
    }

    public static boolean hasCycle(Map<Long, Set<Long>> dependencies) {
        try {
            validateNoCycles(dependencies);
            return false;
        } catch (CycleDetectedException e) {
            return true;
        }
    }

    private static void dfsDetectCycle(Long node, Map<Long, Set<Long>> dependencies,
                                        Map<Long, Color> colors, List<Long> path) {
        colors.put(node, Color.GRAY);
        path.add(node);

        for (Long dependency : dependencies.getOrDefault(node, Set.of())) {
            Color color = colors.getOrDefault(dependency, Color.WHITE);
            if (color == Color.GRAY) {
                // Found a back-edge to a node currently on the stack -> cycle.
                List<Long> cyclePath = new ArrayList<>(path);
                cyclePath.add(dependency);
                throw new CycleDetectedException(cyclePath);
            } else if (color == Color.WHITE) {
                dfsDetectCycle(dependency, dependencies, colors, path);
            }
            // BLACK dependency: already fully explored via a different path, safe to skip.
        }

        path.remove(path.size() - 1);
        colors.put(node, Color.BLACK);
    }

    /**
     * Kahn's algorithm: repeatedly remove nodes with in-degree zero (in this
     * representation, nodes whose dependencies have all been "removed"),
     * appending them to the order. If not all nodes can be removed, a cycle
     * exists. "In-degree" here is the count of unresolved dependencies of a
     * node -- i.e. dependencies.get(node).size() at the start.
     */
    public static List<Long> topologicalOrder(Map<Long, Set<Long>> dependencies) {
        Map<Long, Integer> inDegree = new HashMap<>();
        // dependents: node -> set of nodes that depend on it (reverse edges)
        Map<Long, Set<Long>> dependents = new HashMap<>();

        for (Long node : dependencies.keySet()) {
            inDegree.putIfAbsent(node, 0);
            dependents.putIfAbsent(node, new LinkedHashSet<>());
        }
        for (Map.Entry<Long, Set<Long>> entry : dependencies.entrySet()) {
            Long node = entry.getKey();
            Set<Long> deps = entry.getValue();
            inDegree.put(node, deps.size());
            for (Long dep : deps) {
                dependents.computeIfAbsent(dep, k -> new LinkedHashSet<>()).add(node);
            }
        }

        Deque<Long> queue = new ArrayDeque<>();
        inDegree.forEach((node, degree) -> {
            if (degree == 0) {
                queue.add(node);
            }
        });

        List<Long> order = new ArrayList<>();
        while (!queue.isEmpty()) {
            Long node = queue.poll();
            order.add(node);
            for (Long dependent : dependents.getOrDefault(node, Set.of())) {
                int updated = inDegree.merge(dependent, -1, Integer::sum);
                if (updated == 0) {
                    queue.add(dependent);
                }
            }
        }

        if (order.size() != dependencies.size()) {
            throw new CycleDetectedException(new ArrayList<>(dependencies.keySet()));
        }
        return order;
    }

    /**
     * The initial set of ready tasks for a freshly submitted workflow: tasks
     * that declare zero dependencies.
     */
    public static Set<Long> computeInitialReadyTasks(Map<Long, Set<Long>> dependencies) {
        Set<Long> ready = new LinkedHashSet<>();
        for (Map.Entry<Long, Set<Long>> entry : dependencies.entrySet()) {
            if (entry.getValue().isEmpty()) {
                ready.add(entry.getKey());
            }
        }
        return ready;
    }

    /**
     * The core dependency-resolution step used after a task completes:
     * given the full DAG, the set of tasks already completed, and the set
     * of tasks that have already been marked ready/started (so we don't
     * re-fire them), returns the tasks that are newly unblocked -- every
     * one of their dependencies is now in completedTaskIds, and they
     * haven't already been made ready.
     */
    public static Set<Long> computeNewlyUnblockedTasks(Map<Long, Set<Long>> dependencies,
                                                         Set<Long> completedTaskIds,
                                                         Set<Long> alreadyReadyOrCompletedTaskIds) {
        Set<Long> newlyUnblocked = new LinkedHashSet<>();
        for (Map.Entry<Long, Set<Long>> entry : dependencies.entrySet()) {
            Long taskId = entry.getKey();
            if (alreadyReadyOrCompletedTaskIds.contains(taskId)) {
                continue;
            }
            Set<Long> deps = entry.getValue();
            if (completedTaskIds.containsAll(deps)) {
                newlyUnblocked.add(taskId);
            }
        }
        return newlyUnblocked;
    }

    /** True once every task in the graph is present in completedTaskIds. */
    public static boolean isWorkflowComplete(Map<Long, Set<Long>> dependencies, Set<Long> completedTaskIds) {
        return completedTaskIds.containsAll(dependencies.keySet());
    }

    public static Set<Long> allNodeIds(Map<Long, Set<Long>> dependencies) {
        return new HashSet<>(dependencies.keySet());
    }
}
