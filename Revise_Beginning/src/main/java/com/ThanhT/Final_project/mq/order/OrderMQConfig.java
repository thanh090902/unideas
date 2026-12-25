package com.ThanhT.Final_project.mq.order;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OrderMQConfig {

    public static final String EXCHANGE = "order.exchange";
    public static final String ROUTING_KEY_PAID = "order.payment.succeeded";
    public static final String ROUTING_KEY_FAILED = "order.payment.failed";
    public static final String QUEUE_FULFILLMENT = "q.order-fulfillment";
    public static final String QUEUE_NOTIFY = "q.order-notify";

    @Bean
    public TopicExchange orderExchange() {
        return new TopicExchange(EXCHANGE);
    }

    @Bean
    public Queue orderFulfillmentQueue() {
        return new Queue(QUEUE_FULFILLMENT);
    }

    @Bean
    public Queue orderNotifyQueue() {
        return new Queue(QUEUE_NOTIFY);
    }

    @Bean
    public Binding orderFulfillmentBinding(Queue orderFulfillmentQueue, TopicExchange orderExchange) {
        return BindingBuilder.bind(orderFulfillmentQueue).to(orderExchange).with(ROUTING_KEY_PAID);
    }

    @Bean
    public Binding orderNotifyBinding(Queue orderNotifyQueue, TopicExchange orderExchange) {
        return BindingBuilder.bind(orderNotifyQueue).to(orderExchange).with(ROUTING_KEY_FAILED);
    }
}
