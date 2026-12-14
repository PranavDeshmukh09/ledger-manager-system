package com.ledgerflow.event;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitMqConfig {

    public static final String EVENTS_EXCHANGE = "ledgerflow.events";
    public static final String AUDIT_QUEUE = "ledgerflow.audit.queue";
    public static final String AUDIT_ROUTING_KEY = "ledgerflow.#";
    public static final String DLX_EXCHANGE = "ledgerflow.dlx";
    public static final String AUDIT_DLQ = "ledgerflow.audit.dlq";

    @Bean
    public TopicExchange ledgerflowEventsExchange() {
        return new TopicExchange(EVENTS_EXCHANGE, true, false);
    }

    @Bean
    public TopicExchange deadLetterExchange() {
        return new TopicExchange(DLX_EXCHANGE, true, false);
    }

    @Bean
    public Queue auditQueue() {
        return QueueBuilder.durable(AUDIT_QUEUE)
                .withArgument("x-dead-letter-exchange", DLX_EXCHANGE)
                .withArgument("x-dead-letter-routing-key", AUDIT_DLQ)
                .build();
    }

    @Bean
    public Queue auditDeadLetterQueue() {
        return QueueBuilder.durable(AUDIT_DLQ).build();
    }

    @Bean
    public Binding auditBinding(Queue auditQueue, TopicExchange ledgerflowEventsExchange) {
        return BindingBuilder.bind(auditQueue)
                .to(ledgerflowEventsExchange)
                .with(AUDIT_ROUTING_KEY);
    }

    @Bean
    public Binding auditDlqBinding(Queue auditDeadLetterQueue, TopicExchange deadLetterExchange) {
        return BindingBuilder.bind(auditDeadLetterQueue)
                .to(deadLetterExchange)
                .with(AUDIT_DLQ);
    }

    @Bean
    public MessageConverter jacksonMessageConverter() {
        return new Jackson2JsonMessageConverter();
    }
}
