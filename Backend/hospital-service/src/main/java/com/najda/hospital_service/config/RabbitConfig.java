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
 * Configuration RabbitMQ du service hopital.
 *
 * Ce fichier repond a 4 questions :
 *   1. Quels exchanges (tris postaux) existent ?          -> section "Exchanges"
 *   2. Quelles files (boites aux lettres) j'ai ?          -> section "Files"
 *   3. Quels messages vont dans quelle file ?             -> section "Bindings"
 *   4. Comment lire le JSON des messages ?                -> section "Conversion JSON"
 *
 * Tout est "durable" : exchanges et files survivent a un redemarrage de RabbitMQ.
 * Si RabbitMQ est absent au demarrage, le service demarre quand meme :
 * la declaration est faite a la premiere connexion reussie.
 */
@Configuration // Spring lit cette classe au demarrage et cree les objets declares avec @Bean
public class RabbitConfig {

    // ------------------------------------------------------------------
    // NOMS (constantes) : ecrits une seule fois, reutilises partout
    // (par exemple dans @RabbitListener(queues = RabbitConfig.DISPATCH_QUEUE))
    // ------------------------------------------------------------------

    // Exchanges des AUTRES services : c'est eux qui y publient leurs messages.
    // Type "topic" = RabbitMQ route chaque message selon sa routing key.
    public static final String DISPATCH_EXCHANGE = "dispatch.events";
    public static final String TRACKING_EXCHANGE = "tracking.events";
    public static final String INCIDENT_EXCHANGE = "incident.events";

    // Exchange de MON service : c'est moi qui y publie (via l'outbox).
    // Aucune file n'est declaree dessus : personne ne consomme mes evenements
    // pour l'instant. C'est une limite connue.
    public static final String HOSPITAL_EXCHANGE = "hospital.events";

    // MES files : une par source d'evenements (les boites aux lettres du service)
    public static final String DISPATCH_QUEUE = "hospital.dispatch.queue";
    public static final String TRACKING_QUEUE = "hospital.tracking.queue";
    public static final String INCIDENT_QUEUE = "hospital.incident.queue";

    // ------------------------------------------------------------------
    // 1. EXCHANGES = les "tris postaux"
    // Parametres de TopicExchange(nom, durable, autoDelete) :
    //   durable = true      -> survit a un redemarrage de RabbitMQ
    //   autoDelete = false  -> n'est pas supprime quand plus personne ne l'utilise
    // Je declare aussi les exchanges des autres : ainsi mes bindings fonctionnent
    // meme si leur service n'a pas encore demarre. Ils doivent avoir les memes
    // reglages que chez eux (topic, durable), sinon RabbitMQ refuse.
    // ------------------------------------------------------------------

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

    // Mon exchange : l'OutboxRelay y envoie mes evenements
    // (hospital.capacity.updated, hospital.arrival.received, hospital.ehr.received)
    @Bean
    public TopicExchange hospitalExchange() {
        return new TopicExchange(HOSPITAL_EXCHANGE, true, false);
    }

    // ------------------------------------------------------------------
    // 2. FILES = mes "boites aux lettres"
    // Parametres de Queue(nom, durable) : durable = true -> la file et ses
    // messages en attente survivent a un redemarrage de RabbitMQ.
    // C'est mon service qui cree ses files, pas RabbitMQ qui decide.
    // ------------------------------------------------------------------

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

    // ------------------------------------------------------------------
    // 3. BINDINGS = les "regles de tri" : quel message va dans quelle file
    // Un binding relie : une FILE  +  un EXCHANGE  +  une ROUTING KEY.
    // Lecture :  "dans cette file, mets les messages de cet exchange
    //            dont la routing key correspond a ce motif".
    //
    // Les deux symboles utiles :
    //   #  = n'importe quoi derriere   (dispatch.#  = tout ce qui commence par dispatch.)
    //   texte exact = seulement cette cle (tracking.eta.updated)
    // ------------------------------------------------------------------

    // Je veux TOUS les evenements de Dispatch :
    // dispatch.ambulance.assigned, dispatch.patient.delivered, etc.
    @Bean
    public Binding dispatchBinding() {
        return BindingBuilder.bind(hospitalDispatchQueue()).to(dispatchExchange()).with("dispatch.#");
    }

    // Je veux SEULEMENT la mise a jour de l'ETA (heure d'arrivee estimee)
    // du suivi en direct, pas les autres evenements de tracking.
    @Bean
    public Binding trackingEtaBinding() {
        return BindingBuilder.bind(hospitalTrackingQueue()).to(trackingExchange()).with("tracking.eta.updated");
    }

    // Incident annule : deux bindings vers la MEME file hospital.incident.queue
    @Bean
    public Binding incidentCancelledBinding() {
        return BindingBuilder.bind(hospitalIncidentQueue()).to(incidentExchange()).with("incident.cancelled");
    }

    // Incident cloture : les arrivees non finales de cet incident sont annulees
    @Bean
    public Binding incidentClosedBinding() {
        return BindingBuilder.bind(hospitalIncidentQueue()).to(incidentExchange()).with("incident.closed");
    }

    // ------------------------------------------------------------------
    // 4. CONVERSION JSON <-> objets Java (Jackson 3)
    // Les messages RabbitMQ sont du texte JSON. Ce convertisseur le transforme
    // en objet Java (DispatchEvent, EtaUpdatedEvent, IncidentEvent...)
    // avant d'appeler la methode @RabbitListener.
    // ------------------------------------------------------------------
    @Bean
    public MessageConverter jsonMessageConverter() {
        // FAIL_ON_UNKNOWN_PROPERTIES desactive : si un autre service ajoute un champ
        // que je ne connais pas, je l'ignore au lieu de planter. Je ne declare
        // que les champs dont j'ai besoin.
        JsonMapper mapper = JsonMapper.builder()
                .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
                .build();
        JacksonJsonMessageConverter converter = new JacksonJsonMessageConverter(mapper);

        // Le type cible est celui du PARAMETRE de ma methode @RabbitListener.
        // Je n'utilise pas l'en-tete __TypeId__ du message : il contiendrait le nom
        // d'une classe Java de l'autre service, que je n'ai pas chez moi.
        converter.setAlwaysConvertToInferredType(true);
        return converter;
    }
}
