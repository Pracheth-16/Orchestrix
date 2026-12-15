package com.orchestrix.common.messaging;

/**
 * Names of exchanges, queues, and routing keys shared by every service.
 * Declaring these as Spring beans (see RabbitTopologyConfig in each service
 * that needs them) keeps topology declarative and idempotent -- RabbitMQ
 * no-ops re-declaring an identical exchange/queue/binding.
 */
public final class RabbitConstants {

    private RabbitConstants() {
    }

    // Single topic exchange all orchestration events flow through.
    public static final String ORCHESTRATION_EXCHANGE = "orchestration.exchange";
    public static final String DLX_EXCHANGE = "orchestration.dlx";

    // Routing keys / event types
    public static final String TASK_READY_ROUTING_KEY = "task.ready";
    public static final String TASK_COMPLETED_ROUTING_KEY = "task.completed";
    public static final String TASK_FAILED_ROUTING_KEY = "task.failed";
    public static final String WORKFLOW_COMPLETED_ROUTING_KEY = "workflow.completed";
    public static final String WORKFLOW_FAILED_ROUTING_KEY = "workflow.failed";

    // Queues
    public static final String TASK_READY_QUEUE = "task.ready.queue";
    public static final String TASK_COMPLETED_QUEUE = "task.completed.queue";
    public static final String TASK_FAILED_QUEUE = "task.failed.queue";
    public static final String WORKFLOW_COMPLETED_QUEUE = "workflow.completed.notification.queue";
    public static final String WORKFLOW_FAILED_QUEUE = "workflow.failed.notification.queue";
    public static final String TASK_FAILED_NOTIFICATION_QUEUE = "task.failed.notification.queue";

    // Dead-letter queue for tasks whose retries are exhausted
    public static final String TASK_READY_DLQ = "task.ready.dlq";
    public static final String DLQ_ROUTING_KEY = "task.ready.dlq";
}
