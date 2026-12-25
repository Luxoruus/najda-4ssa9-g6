package com.najda.hospital_service.client;

import com.najda.hospital_service.dto.MeasurementResponse;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * Client REST du service Health Monitoring.
 * - name : nom du service dans Eureka ;
 * - url : facultative. Si elle est vide, l'adresse est trouvée par Eureka ;
 * - contextId : nom utilisé dans application.properties pour régler les timeouts ;
 * - configuration : ajoute le jeton Keycloak, pour ce client seulement.
 */
@FeignClient(
        contextId = "healthMonitoringClient",
        name = "${hospital.health-monitoring.service-name}",
        url = "${hospital.health-monitoring.url:}",
        configuration = HealthMonitoringFeignConfig.class
)
public interface HealthMonitoringClient {

    // Dernière mesure d'un patient. Lève FeignException.NotFound (404) s'il n'a aucune mesure.
    @GetMapping("/api/v1/measurements/latest")
    MeasurementResponse latest(@RequestParam("patientId") Long patientId);
}
