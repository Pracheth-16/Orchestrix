package com.orchestrix.common.messaging;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Declares the full messaging topology (exchanges, queues, bindings) shared
 * by all services. Every service imports this class (via component scan of
 * the com.orchestrix base package) so the topology is defined exactly once
 * and RabbitMQ ends up in the same state regardless of which service starts
 * first -- declarations are idempotent.
 */
@Configuration
public class RabbitTopologyConfig {

    @Bean
    public MessageConverter jsonMessageConverter() {
        return new Jackson2JsonMessageConverter();
    }

    @Bean
    public TopicExchange orchestrationExchange() {
        return new TopicExchange(RabbitConstants.ORCHESTRATION_EXCHANGE, true, false);
    }

    @Bean
    public TopicExchange deadLetterExchange() {
        return new TopicExchange(RabbitConstants.DLX_EXCHANGE, true, false);
    }

    // ---- task.ready: consumed by task-execution-service, dead-letters to task.ready.dlq ----

    @Bean
    public Queue taskReadyQueue() {
        return QueueBuilder.durable(RabbitConstants.TASK_READY_QUEUE)
                .withArgument("x-dead-letter-exchange", RabbitConstants.DLX_EXCHANGE)
                .withArgument("x-dead-letter-routing-key", RabbitConstants.DLQ_ROUTING_KEY)
                .build();
    }

    @Bean
    public Binding taskReadyBinding(@Qualifier("taskReadyQueue") Queue taskReadyQueue,
                                     @Qualifier("orchestrationExchange") TopicExchange orchestrationExchange) {
        return BindingBuilder.bind(taskReadyQueue).to(orchestrationExchange).with(RabbitConstants.TASK_READY_ROUTING_KEY);
    }

    @Bean
    public Queue taskReadyDlq() {
        return QueueBuilder.durable(RabbitConstants.TASK_READY_DLQ).build();
    }

    @Bean
    public Binding taskReadyDlqBinding(@Qualifier("taskReadyDlq") Queue taskReadyDlq,
                                        @Qualifier("deadLetterExchange") TopicExchange deadLetterExchange) {
        return BindingBuilder.bind(taskReadyDlq).to(deadLetterExchange).with(RabbitConstants.DLQ_ROUTING_KEY);
    }

    // ---- task.completed: consumed by workflow-service ----

    @Bean
    public Queue taskCompletedQueue() {
        return QueueBuilder.durable(RabbitConstants.TASK_COMPLETED_QUEUE).build();
    }

    @Bean
    public Binding taskCompletedBinding(@Qualifier("taskCompletedQueue") Queue taskCompletedQueue,
                                         @Qualifier("orchestrationExchange") TopicExchange orchestrationExchange) {
        return BindingBuilder.bind(taskCompletedQueue).to(orchestrationExchange).with(RabbitConstants.TASK_COMPLETED_ROUTING_KEY);
    }

    // ---- task.failed: consumed by workflow-service (to fail the workflow) and notification-service ----

    @Bean
    public Queue taskFailedQueue() {
        return QueueBuilder.durable(RabbitConstants.TASK_FAILED_QUEUE).build();
    }

    @Bean
    public Binding taskFailedBinding(@Qualifier("taskFailedQueue") Queue taskFailedQueue,
                                      @Qualifier("orchestrationExchange") TopicExchange orchestrationExchange) {
        return BindingBuilder.bind(taskFailedQueue).to(orchestrationExchange).with(RabbitConstants.TASK_FAILED_ROUTING_KEY);
    }

    @Bean
    public Queue taskFailedNotificationQueue() {
        return QueueBuilder.durable(RabbitConstants.TASK_FAILED_NOTIFICATION_QUEUE).build();
    }

    @Bean
    public Binding taskFailedNotificationBinding(@Qualifier("taskFailedNotificationQueue") Queue taskFailedNotificationQueue,
                                                  @Qualifier("orchestrationExchange") TopicExchange orchestrationExchange) {
        return BindingBuilder.bind(taskFailedNotificationQueue).to(orchestrationExchange).with(RabbitConstants.TASK_FAILED_ROUTING_KEY);
    }

    // ---- workflow.completed / workflow.failed: consumed by notification-service ----

    @Bean
    public Queue workflowCompletedQueue() {
        return QueueBuilder.durable(RabbitConstants.WORKFLOW_COMPLETED_QUEUE).build();
    }

    @Bean
    public Binding workflowCompletedBinding(@Qualifier("workflowCompletedQueue") Queue workflowCompletedQueue,
                                             @Qualifier("orchestrationExchange") TopicExchange orchestrationExchange) {
        return BindingBuilder.bind(workflowCompletedQueue).to(orchestrationExchange).with(RabbitConstants.WORKFLOW_COMPLETED_ROUTING_KEY);
    }

    @Bean
    public Queue workflowFailedQueue() {
        return QueueBuilder.durable(RabbitConstants.WORKFLOW_FAILED_QUEUE).build();
    }

    @Bean
    public Binding workflowFailedBinding(@Qualifier("workflowFailedQueue") Queue workflowFailedQueue,
                                          @Qualifier("orchestrationExchange") TopicExchange orchestrationExchange) {
        return BindingBuilder.bind(workflowFailedQueue).to(orchestrationExchange).with(RabbitConstants.WORKFLOW_FAILED_ROUTING_KEY);
    }
}
