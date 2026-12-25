package com.ThanhT.Final_project.config;

import org.springframework.amqp.support.converter.JacksonJsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitConfig {

    // Using JSON instead of Spring AMQP's default Java serialization - so the payload is readable
    // from outside (e.g. debugging via the RabbitMQ management UI) and to avoid classpath coupling
    // between producer/consumer. JacksonJsonMessageConverter (Jackson 3, tools.jackson.*) -
    // Jackson2JsonMessageConverter has been deprecated since Spring Boot 4.1 moved to Jackson 3.
    @Bean
    public MessageConverter jsonMessageConverter() {
        return new JacksonJsonMessageConverter();
    }
}
