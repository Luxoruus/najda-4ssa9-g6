package com.najda.notification.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Notification consomme les evenements des autres services (aucune publication).
 * Une file par exchange ; le type est lu dans le champ eventType (ou deduit de la routing key).
 */
@Configuration
public class RabbitConfig {

    public static final String INCIDENT_EXCHANGE = "incident.events";
    public static final String DISPATCH_EXCHANGE = "dispatch.events";
    public static final String TRACKING_EXCHANGE = "tracking.events";

    public static final String INCIDENT_QUEUE = "notification.incident.queue";
    public static final String DISPATCH_QUEUE = "notification.dispatch.queue";
    public static final String TRACKING_QUEUE = "notification.tracking.queue";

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
    Queue incidentQueue() {
        return QueueBuilder.durable(INCIDENT_QUEUE).build();
    }

    @Bean
    Queue dispatchQueue() {
        return QueueBuilder.durable(DISPATCH_QUEUE).build();
    }

    @Bean
    Queue trackingQueue() {
        return QueueBuilder.durable(TRACKING_QUEUE).build();
    }

    /** IncidentCreated, IncidentCancelled, IncidentClosed. */
    @Bean
    Binding incidentBinding() {
        return BindingBuilder.bind(incidentQueue()).to(incidentExchange()).with("incident.#");
    }

    /** AmbulanceAssigned, NoAmbulanceAvailable, AmbulanceOnSite, PatientDelivered... */
    @Bean
    Binding dispatchBinding() {
        return BindingBuilder.bind(dispatchQueue()).to(dispatchExchange()).with("dispatch.#");
    }

    /** Seulement EtaUpdated : les positions (tres frequentes) ne concernent pas Notification. */
    @Bean
    Binding etaBinding() {
        return BindingBuilder.bind(trackingQueue()).to(trackingExchange()).with("tracking.eta.updated");
    }
}
