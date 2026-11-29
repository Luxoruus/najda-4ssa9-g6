package com.najda.ambulancedispatch.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.support.converter.JacksonJsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitConfig {

    public static final String DISPATCH_EXCHANGE = "dispatch.events";
    public static final String INCIDENT_EXCHANGE = "incident.events";
    public static final String TRACKING_EXCHANGE = "tracking.events";

    public static final String INCIDENT_QUEUE = "dispatch.incident.queue";
    public static final String TRACKING_QUEUE = "dispatch.tracking.queue";

    public static final String RK_AMBULANCE_ASSIGNED = "dispatch.ambulance.assigned";
    public static final String RK_NO_AMBULANCE = "dispatch.no.ambulance";
    public static final String RK_AMBULANCE_ONSITE = "dispatch.ambulance.onsite";
    public static final String RK_TRANSPORT_STARTED = "dispatch.transport.started";
    public static final String RK_PATIENT_DELIVERED = "dispatch.patient.delivered";
    public static final String RK_DISPATCH_COMPLETED = "dispatch.completed";
    public static final String RK_DISPATCH_CANCELLED = "dispatch.cancelled";

    @Bean
    public TopicExchange dispatchExchange() {
        return new TopicExchange(DISPATCH_EXCHANGE, true, false);
    }

    @Bean
    public TopicExchange incidentExchange() {
        return new TopicExchange(INCIDENT_EXCHANGE, true, false);
    }

    @Bean
    public TopicExchange trackingExchange() {
        return new TopicExchange(TRACKING_EXCHANGE, true, false);
    }

    @Bean
    public Queue dispatchIncidentQueue() {
        return new Queue(INCIDENT_QUEUE, true);
    }

    @Bean
    public Queue dispatchTrackingQueue() {
        return new Queue(TRACKING_QUEUE, true);
    }

    @Bean
    public Binding incidentEventsBinding(Queue dispatchIncidentQueue, TopicExchange incidentExchange) {
        return BindingBuilder.bind(dispatchIncidentQueue).to(incidentExchange).with("incident.#");
    }

    @Bean
    public Binding trackingEventsBinding(Queue dispatchTrackingQueue, TopicExchange trackingExchange) {
        return BindingBuilder.bind(dispatchTrackingQueue).to(trackingExchange).with("tracking.#");
    }

    /** Messages envoyés en JSON (Jackson 3, Spring Boot 4) */
    @Bean
    public MessageConverter jsonMessageConverter() {
        return new JacksonJsonMessageConverter();
    }
}
