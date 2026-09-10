package com.ThanhT.Final_project.mq.certificate;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class CertificateMQConfig {

    public static final String EXCHANGE = "certificate.exchange";
    public static final String ROUTING_KEY_MINT_REQUESTED = "certificate.mint.requested";
    public static final String QUEUE_MINT = "q.certificate-mint";

    @Bean
    public TopicExchange certificateExchange() {
        return new TopicExchange(EXCHANGE);
    }

    @Bean
    public Queue certificateMintQueue() {
        return new Queue(QUEUE_MINT);
    }

    @Bean
    public Binding certificateMintBinding(Queue certificateMintQueue, TopicExchange certificateExchange) {
        return BindingBuilder.bind(certificateMintQueue).to(certificateExchange).with(ROUTING_KEY_MINT_REQUESTED);
    }
}
