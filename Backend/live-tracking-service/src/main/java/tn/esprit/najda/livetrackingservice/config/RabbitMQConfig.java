package tn.esprit.najda.livetrackingservice.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.support.converter.JacksonJsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.databind.json.JsonMapper;

@Configuration
public class RabbitMQConfig {

    @Value("${tracking.rabbitmq.exchange.tracking}")
    private String trackingExchangeName;

    @Value("${tracking.rabbitmq.exchange.dispatch}")
    private String dispatchExchangeName;

    @Value("${tracking.rabbitmq.exchange.incident}")
    private String incidentExchangeName;

    @Value("${tracking.rabbitmq.queue.dispatch-assigned}")
    private String dispatchAssignedQueueName;

    @Value("${tracking.rabbitmq.queue.ambulance-enroute}")
    private String ambulanceEnRouteQueueName;

    @Value("${tracking.rabbitmq.routing-key.ambulance-enroute}")
    private String ambulanceEnRouteKey;

    @Value("${tracking.rabbitmq.queue.leg-ended}")
    private String legEndedQueueName;

    @Value("${tracking.rabbitmq.routing-key.ambulance-onsite}")
    private String ambulanceOnSiteKey;

    @Value("${tracking.rabbitmq.routing-key.patient-delivered}")
    private String patientDeliveredKey;

    @Value("${tracking.rabbitmq.queue.transport-started}")
    private String transportStartedQueueName;

    @Value("${tracking.rabbitmq.routing-key.transport-started}")
    private String transportStartedKey;

    @Value("${tracking.rabbitmq.queue.dispatch-ended}")
    private String dispatchEndedQueueName;

    @Value("${tracking.rabbitmq.queue.incident-ended}")
    private String incidentEndedQueueName;

    @Value("${tracking.rabbitmq.routing-key.ambulance-assigned}")
    private String ambulanceAssignedKey;

    @Value("${tracking.rabbitmq.routing-key.dispatch-completed}")
    private String dispatchCompletedKey;

    @Value("${tracking.rabbitmq.routing-key.dispatch-cancelled}")
    private String dispatchCancelledKey;

    @Value("${tracking.rabbitmq.routing-key.incident-cancelled}")
    private String incidentCancelledKey;

    @Value("${tracking.rabbitmq.routing-key.incident-closed}")
    private String incidentClosedKey;

    @Bean
    public TopicExchange trackingExchange() {
        return new TopicExchange(trackingExchangeName, true, false);
    }

    @Bean
    public TopicExchange dispatchExchange() {
        return new TopicExchange(dispatchExchangeName, true, false);
    }

    @Bean
    public TopicExchange incidentExchange() {
        return new TopicExchange(incidentExchangeName, true, false);
    }

    @Bean
    public Queue dispatchAssignedQueue() {
        return QueueBuilder.durable(dispatchAssignedQueueName).build();
    }

    @Bean
    public Queue ambulanceEnRouteQueue() {
        return QueueBuilder.durable(ambulanceEnRouteQueueName).build();
    }

    @Bean
    public Binding ambulanceEnRouteBinding(Queue ambulanceEnRouteQueue, TopicExchange dispatchExchange) {
        return BindingBuilder.bind(ambulanceEnRouteQueue)
                .to(dispatchExchange)
                .with(ambulanceEnRouteKey);
    }

    @Bean
    public Queue legEndedQueue() {
        return QueueBuilder.durable(legEndedQueueName).build();
    }

    @Bean
    public Binding ambulanceOnSiteBinding(Queue legEndedQueue, TopicExchange dispatchExchange) {
        return BindingBuilder.bind(legEndedQueue)
                .to(dispatchExchange)
                .with(ambulanceOnSiteKey);
    }

    @Bean
    public Binding patientDeliveredBinding(Queue legEndedQueue, TopicExchange dispatchExchange) {
        return BindingBuilder.bind(legEndedQueue)
                .to(dispatchExchange)
                .with(patientDeliveredKey);
    }

    @Bean
    public Queue transportStartedQueue() {
        return QueueBuilder.durable(transportStartedQueueName).build();
    }

    @Bean
    public Binding transportStartedBinding(Queue transportStartedQueue, TopicExchange dispatchExchange) {
        return BindingBuilder.bind(transportStartedQueue)
                .to(dispatchExchange)
                .with(transportStartedKey);
    }

    @Bean
    public Queue dispatchEndedQueue() {
        return QueueBuilder.durable(dispatchEndedQueueName).build();
    }

    @Bean
    public Queue incidentEndedQueue() {
        return QueueBuilder.durable(incidentEndedQueueName).build();
    }

    @Bean
    public Binding ambulanceAssignedBinding(Queue dispatchAssignedQueue, TopicExchange dispatchExchange) {
        return BindingBuilder.bind(dispatchAssignedQueue)
                .to(dispatchExchange)
                .with(ambulanceAssignedKey);
    }

    @Bean
    public Binding dispatchCompletedBinding(Queue dispatchEndedQueue, TopicExchange dispatchExchange) {
        return BindingBuilder.bind(dispatchEndedQueue)
                .to(dispatchExchange)
                .with(dispatchCompletedKey);
    }

    @Bean
    public Binding dispatchCancelledBinding(Queue dispatchEndedQueue, TopicExchange dispatchExchange) {
        return BindingBuilder.bind(dispatchEndedQueue)
                .to(dispatchExchange)
                .with(dispatchCancelledKey);
    }

    @Bean
    public Binding incidentCancelledBinding(Queue incidentEndedQueue, TopicExchange incidentExchange) {
        return BindingBuilder.bind(incidentEndedQueue)
                .to(incidentExchange)
                .with(incidentCancelledKey);
    }

    @Bean
    public Binding incidentClosedBinding(Queue incidentEndedQueue, TopicExchange incidentExchange) {
        return BindingBuilder.bind(incidentEndedQueue)
                .to(incidentExchange)
                .with(incidentClosedKey);
    }

    @Bean
    public MessageConverter rabbitMessageConverter(JsonMapper jsonMapper) {
        JacksonJsonMessageConverter converter = new JacksonJsonMessageConverter(jsonMapper);
        converter.setAlwaysConvertToInferredType(true);
        return converter;
    }
}