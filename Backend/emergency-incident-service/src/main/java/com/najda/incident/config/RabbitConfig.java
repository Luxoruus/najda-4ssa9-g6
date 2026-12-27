package com.najda.incident.config;

import org.springframework.amqp.core.*;
import org.springframework.amqp.support.converter.JacksonJsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitConfig {

    // Exchanges (type topic)
    public static final String MONITORING_EXCHANGE = "monitoring.events";
    public static final String INCIDENT_EXCHANGE = "incident.events";
    public static final String DISPATCH_EXCHANGE = "dispatch.events";
    public static final String TRACKING_EXCHANGE = "tracking.events";

    // Files de ce service
    public static final String MONITORING_QUEUE = "incident.monitoring.queue";
    public static final String DISPATCH_QUEUE = "incident.dispatch.queue";

    // Routing keys publiees par ce service
    public static final String INCIDENT_CREATED_KEY = "incident.created";
    public static final String INCIDENT_CANCELLED_KEY = "incident.cancelled";
    public static final String INCIDENT_CLOSED_KEY = "incident.closed";

    // Routing key de Live Tracking consommee ici
    public static final String ETA_UPDATED_KEY = "tracking.eta.updated";

    @Bean
    TopicExchange monitoringExchange() {
        return new TopicExchange(MONITORING_EXCHANGE, true, false);
    }

    @Bean
    TopicExchange incidentExchange() {
        return new TopicExchange(INCIDENT_EXCHANGE, true, false);
    }

    @Bean
    TopicExchange dispatchExchange() {
        return new TopicExchange(DISPATCH_EXCHANGE, true, false);
    }

    @Bean
    TopicExchange trackingExchange() {
        return new TopicExchange(TRACKING_EXCHANGE, true, false);
    }

    @Bean
    Queue monitoringQueue() {
        return QueueBuilder.durable(MONITORING_QUEUE).build();
    }

    @Bean
    Queue dispatchQueue() {
        return QueueBuilder.durable(DISPATCH_QUEUE).build();
    }

    /** FallDetected, VitalSignAbnormal, SosTriggered. */
    @Bean
    Binding monitoringBinding(Queue monitoringQueue, TopicExchange monitoringExchange) {
        return BindingBuilder.bind(monitoringQueue).to(monitoringExchange).with("monitoring.#");
    }

    /** Tous les evenements de Dispatch : le listener trie par eventType. */
    @Bean
    Binding dispatchBinding(Queue dispatchQueue, TopicExchange dispatchExchange) {
        return BindingBuilder.bind(dispatchQueue).to(dispatchExchange).with("#");
    }

    /** EtaUpdated de Live Tracking, dans la meme file. */
    @Bean
    Binding etaBinding(Queue dispatchQueue, TopicExchange trackingExchange) {
        return BindingBuilder.bind(dispatchQueue).to(trackingExchange).with(ETA_UPDATED_KEY);
    }

    /**
     * JSON avec Jackson 3 (Spring Boot 4).
     * Le type est deduit du parametre de la methode @RabbitListener, et non de l'en-tete __TypeId__
     * qui contient le nom d'une classe d'un autre service.
     */
    @Bean
    MessageConverter jsonMessageConverter() {
        JacksonJsonMessageConverter converter = new JacksonJsonMessageConverter();
        converter.setAlwaysConvertToInferredType(true);
        return converter;
    }
}
