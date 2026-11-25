package com.ThanhT.Final_project.mq.cheer;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class CheerMQConfig {

    public static final String EXCHANGE = "cheer.exchange";
    public static final String ROUTING_KEY_CHEER_SENT = "course.cheer.sent";
    public static final String QUEUE_CHEER_EMAIL = "q.cheer-email";

    @Bean
    public TopicExchange cheerExchange() {
        return new TopicExchange(EXCHANGE);
    }

    @Bean
    public Queue cheerEmailQueue() {
        return new Queue(QUEUE_CHEER_EMAIL);
    }

    @Bean
    public Binding cheerEmailBinding(Queue cheerEmailQueue, TopicExchange cheerExchange) {
        return BindingBuilder.bind(cheerEmailQueue).to(cheerExchange).with(ROUTING_KEY_CHEER_SENT);
    }
}
