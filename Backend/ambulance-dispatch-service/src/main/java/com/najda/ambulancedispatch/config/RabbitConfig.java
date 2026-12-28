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
    public static final String INCIDENT_STATUS_QUEUE = "dispatch.incident.status.queue";
    public static final String TRACKING_QUEUE = "dispatch.tracking.queue";
    public static final String ARRIVAL_QUEUE = "dispatch.arrival.queue";

    public static final String RK_INCIDENT_CREATED = "incident.created";
    public static final String RK_INCIDENT_CANCELLED = "incident.cancelled";
    public static final String RK_INCIDENT_CLOSED = "incident.closed";
    public static final String RK_TRACKING_POSITION_UPDATED = "tracking.ambulance.location.updated";
    public static final String RK_TRACKING_AMBULANCE_ARRIVED = "tracking.ambulance.arrived";

    public static final String RK_AMBULANCE_ASSIGNED = "dispatch.ambulance.assigned";
    public static final String RK_NO_AMBULANCE = "dispatch.no.ambulance";
    public static final String RK_AMBULANCE_ENROUTE = "dispatch.ambulance.enroute";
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
    public Queue dispatchIncidentStatusQueue() {
        return new Queue(INCIDENT_STATUS_QUEUE, true);
    }

    @Bean
    public Queue dispatchTrackingQueue() {
        return new Queue(TRACKING_QUEUE, true);
    }

    @Bean
    public Queue dispatchArrivalQueue() {
        return new Queue(ARRIVAL_QUEUE, true);
    }

    @Bean
    public Binding incidentEventsBinding(Queue dispatchIncidentQueue, TopicExchange incidentExchange) {
        return BindingBuilder.bind(dispatchIncidentQueue).to(incidentExchange).with(RK_INCIDENT_CREATED);
    }

    @Bean
    public Binding incidentCancelledBinding(Queue dispatchIncidentStatusQueue, TopicExchange incidentExchange) {
        return BindingBuilder.bind(dispatchIncidentStatusQueue).to(incidentExchange).with(RK_INCIDENT_CANCELLED);
    }

    @Bean
    public Binding incidentClosedBinding(Queue dispatchIncidentStatusQueue, TopicExchange incidentExchange) {
        return BindingBuilder.bind(dispatchIncidentStatusQueue).to(incidentExchange).with(RK_INCIDENT_CLOSED);
    }

    @Bean
    public Binding trackingEventsBinding(Queue dispatchTrackingQueue, TopicExchange trackingExchange) {
        return BindingBuilder.bind(dispatchTrackingQueue).to(trackingExchange).with(RK_TRACKING_POSITION_UPDATED);
    }

    @Bean
    public Binding arrivalBinding(Queue dispatchArrivalQueue, TopicExchange trackingExchange) {
        return BindingBuilder.bind(dispatchArrivalQueue).to(trackingExchange).with(RK_TRACKING_AMBULANCE_ARRIVED);
    }

    /** Messages envoyés en JSON (Jackson 3, Spring Boot 4) avec inférence du type cible (ignore __TypeId__ externe). */
    @Bean
    public MessageConverter jsonMessageConverter() {
        JacksonJsonMessageConverter converter = new JacksonJsonMessageConverter();
        converter.setAlwaysConvertToInferredType(true);
        return converter;
    }
}
