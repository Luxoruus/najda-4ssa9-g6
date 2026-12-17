package com.najda.hospital_service.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.support.converter.JacksonJsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.json.JsonMapper;

/**
 * Configuration RabbitMQ : exchanges des autres services, files du service hôpital et liaisons.
 * Tout est déclaré "durable" pour survivre à un redémarrage de RabbitMQ.
 * Si RabbitMQ est absent, le service démarre quand même : la déclaration est faite
 * à la première connexion réussie.
 */
@Configuration
public class RabbitConfig {

    // Exchanges (de type topic) publiés par les autres microservices
    public static final String DISPATCH_EXCHANGE = "dispatch.events";
    public static final String TRACKING_EXCHANGE = "tracking.events";
    public static final String INCIDENT_EXCHANGE = "incident.events";

    // Exchange (topic) sur lequel le service hôpital publie ses propres événements.
    // Aucune file n'est déclarée : personne ne les consomme pour l'instant.
    public static final String HOSPITAL_EXCHANGE = "hospital.events";

    // Files propres au service hôpital
    public static final String DISPATCH_QUEUE = "hospital.dispatch.queue";
    public static final String TRACKING_QUEUE = "hospital.tracking.queue";
    public static final String INCIDENT_QUEUE = "hospital.incident.queue";

    // --- Exchanges ---

    @Bean
    public TopicExchange dispatchExchange() {
        return new TopicExchange(DISPATCH_EXCHANGE, true, false);
    }

    @Bean
    public TopicExchange trackingExchange() {
        return new TopicExchange(TRACKING_EXCHANGE, true, false);
    }

    @Bean
    public TopicExchange incidentExchange() {
        return new TopicExchange(INCIDENT_EXCHANGE, true, false);
    }

    // Exchange des événements publiés par le service hôpital (outbox)
    @Bean
    public TopicExchange hospitalExchange() {
        return new TopicExchange(HOSPITAL_EXCHANGE, true, false);
    }

    // --- Files ---

    @Bean
    public Queue hospitalDispatchQueue() {
        return new Queue(DISPATCH_QUEUE, true);
    }

    @Bean
    public Queue hospitalTrackingQueue() {
        return new Queue(TRACKING_QUEUE, true);
    }

    @Bean
    public Queue hospitalIncidentQueue() {
        return new Queue(INCIDENT_QUEUE, true);
    }

    // --- Liaisons (bindings) ---

    // Tous les événements du dispatch (dispatch.ambulance.assigned, dispatch.patient.delivered...)
    @Bean
    public Binding dispatchBinding() {
        return BindingBuilder.bind(hospitalDispatchQueue()).to(dispatchExchange()).with("dispatch.#");
    }

    // Seulement les mises à jour d'ETA du suivi en direct
    @Bean
    public Binding trackingEtaBinding() {
        return BindingBuilder.bind(hospitalTrackingQueue()).to(trackingExchange()).with("tracking.eta.updated");
    }

    // Incident annulé
    @Bean
    public Binding incidentCancelledBinding() {
        return BindingBuilder.bind(hospitalIncidentQueue()).to(incidentExchange()).with("incident.cancelled");
    }

    // Incident clôturé (les arrivées non finales de l'incident sont annulées)
    @Bean
    public Binding incidentClosedBinding() {
        return BindingBuilder.bind(hospitalIncidentQueue()).to(incidentExchange()).with("incident.closed");
    }

    // --- Conversion JSON <-> objets Java (Jackson 3) ---

    // Le type cible est celui du paramètre de la méthode @RabbitListener,
    // et non l'en-tête __TypeId__ (qui contiendrait une classe d'un autre service).
    // Les champs JSON inconnus sont ignorés : on ne déclare que les champs utiles.
    @Bean
    public MessageConverter jsonMessageConverter() {
        JsonMapper mapper = JsonMapper.builder()
                .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
                .build();
        JacksonJsonMessageConverter converter = new JacksonJsonMessageConverter(mapper);
        converter.setAlwaysConvertToInferredType(true);
        return converter;
    }
}
