package com.ThanhT.Final_project.mq.urgency;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class UrgencyMQConfig {

    public static final String EXCHANGE = "urgency.exchange";
    public static final String ROUTING_KEY_URGENT_DETECTED = "post.urgent.detected";
    public static final String QUEUE_URGENT_NOTIFY = "q.urgent-notify";

    @Bean
    public TopicExchange urgencyExchange() {
        return new TopicExchange(EXCHANGE);
    }

    @Bean
    public Queue urgentNotifyQueue() {
        return new Queue(QUEUE_URGENT_NOTIFY);
    }

    @Bean
    public Binding urgentNotifyBinding(Queue urgentNotifyQueue, TopicExchange urgencyExchange) {
        return BindingBuilder.bind(urgentNotifyQueue).to(urgencyExchange).with(ROUTING_KEY_URGENT_DETECTED);
    }
}
