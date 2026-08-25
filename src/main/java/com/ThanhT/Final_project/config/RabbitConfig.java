package com.ThanhT.Final_project.config;

import org.springframework.amqp.support.converter.JacksonJsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitConfig {

    // Dung JSON thay vi Java serialization mac dinh cua Spring AMQP - de doc duoc payload
    // tu ben ngoai (vd debug qua RabbitMQ management UI) va tranh rang buoc classpath giua producer/consumer.
    // JacksonJsonMessageConverter (Jackson 3, tools.jackson.*) - Jackson2JsonMessageConverter da bi deprecated
    // tu khi Spring Boot 4.1 chuyen sang Jackson 3.
    @Bean
    public MessageConverter jsonMessageConverter() {
        return new JacksonJsonMessageConverter();
    }
}
