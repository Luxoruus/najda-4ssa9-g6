package com.najda.gateway.config;

import org.springframework.cloud.gateway.route.RouteLocator;
import org.springframework.cloud.gateway.route.builder.GatewayFilterSpec;
import org.springframework.cloud.gateway.route.builder.RouteLocatorBuilder;
import org.springframework.cloud.gateway.route.builder.UriSpec;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Routes de la Gateway.
 * lb://nom-du-service : l'adresse reelle est demandee a Eureka (avec repartition de charge
 * s'il y a plusieurs instances). Les chemins sont ceux des controllers de chaque microservice.
 */
@Configuration
public class GatewayRoutesConfig {

    @Bean
    public RouteLocator najdaRoutes(RouteLocatorBuilder builder) {
        return builder.routes()
                // Patient (Nour) : fiches patients et comptes (/api/users, utilisé à la création d'un patient)
                .route("patient-service", r -> r
                        .path("/api/patients/**", "/api/users/**")
                        .filters(GatewayRoutesConfig::dedupeCors)
                        .uri("lb://patient-service"))
                // Health Monitoring (Samar)
                .route("health-monitoring-service", r -> r
                        .path("/api/v1/devices/**", "/api/v1/measurements/**", "/api/v1/thresholds/**",
                                "/api/v1/anomalies/**", "/api/v1/sos", "/api/v1/simulator/**")
                        .filters(GatewayRoutesConfig::dedupeCors)
                        .uri("lb://health-monitoring-service"))
                // Emergency (Incident) (Khouloud)
                .route("emergency-incident-service", r -> r
                        .path("/api/v1/incidents/**", "/api/v1/alerts/**")
                        .filters(GatewayRoutesConfig::dedupeCors)
                        .uri("lb://emergency-incident-service"))
                // Hospital (Farah)
                .route("hospital-service", r -> r
                        .path("/api/hospitals/**")
                        .filters(GatewayRoutesConfig::dedupeCors)
                        .uri("lb://hospital-service"))
                // Ambulance & Dispatch (Meriem)
                .route("ambulance-dispatch-service", r -> r
                        .path("/api/v1/ambulances/**", "/api/v1/crews/**", "/api/v1/dispatches/**",
                                "/api/v1/events/**")
                        .filters(GatewayRoutesConfig::dedupeCors)
                        .uri("lb://ambulance-dispatch-service"))
                // Live Tracking (Mohamed Dhia) : REST
                .route("live-tracking-service", r -> r
                        .path("/api/v1/tracking/**")
                        .filters(GatewayRoutesConfig::dedupeCors)
                        .uri("lb://live-tracking-service"))
                // Live Tracking : WebSocket (positions en temps reel)
                .route("live-tracking-websocket", r -> r
                        .path("/ws/v1/tracking/live/**")
                        .uri("lb:ws://live-tracking-service"))
                // Notification (service commun)
                .route("notification-service", r -> r
                        .path("/api/v1/notifications/**")
                        .filters(GatewayRoutesConfig::dedupeCors)
                        .uri("lb://notification-service"))
                .build();
    }

    /**
     * La Gateway gere CORS pour tout le projet. Si un service ajoute aussi ses propres en-tetes CORS
     * (ex. CorsConfig de Dispatch), le navigateur refuse une reponse avec l'en-tete en double :
     * on n'en garde qu'un.
     */
    private static UriSpec dedupeCors(GatewayFilterSpec f) {
        return f.dedupeResponseHeader("Access-Control-Allow-Origin Access-Control-Allow-Credentials", "RETAIN_FIRST");
    }
}
