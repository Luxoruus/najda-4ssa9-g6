package com.najda.healthmonitoring.config;

import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.support.converter.JacksonJsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitConfig {

    /** Exchange de type topic : chaque consommateur choisit les routing keys qui l'intéressent */
    public static final String EXCHANGE = "monitoring.events";

    public static final String RK_FALL = "monitoring.fall.detected";
    public static final String RK_VITALS = "monitoring.vitals.abnormal";
    public static final String RK_SOS = "monitoring.sos.triggered";

    @Bean
    public TopicExchange monitoringExchange() {
        return new TopicExchange(EXCHANGE, true, false);
    }

    /** Messages envoyés en JSON (Jackson 3, Spring Boot 4) */
    @Bean
    public MessageConverter jsonMessageConverter() {
        return new JacksonJsonMessageConverter();
    }
}
