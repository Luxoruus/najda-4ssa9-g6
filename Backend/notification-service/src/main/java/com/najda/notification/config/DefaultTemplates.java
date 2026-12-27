package com.najda.notification.config;

import com.najda.notification.entity.NotificationTemplate;
import com.najda.notification.repository.NotificationTemplateRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import java.util.List;

import static com.najda.notification.entity.enums.Channel.*;
import static com.najda.notification.entity.enums.RecipientRole.*;

/**
 * Modeles crees au premier demarrage (si la collection est vide).
 * Variables : champs des evenements ({incidentId}, {patientId}, {severity}, {hospitalName},
 * {plateNumber}, {reason}...) et {eta} (minutes).
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DefaultTemplates implements ApplicationRunner {

    private final NotificationTemplateRepository templateRepository;

    @Override
    public void run(ApplicationArguments args) {
        if (templateRepository.count() > 0) {
            return;
        }
        List<NotificationTemplate> defaults = List.of(
                // Incident
                new NotificationTemplate("IncidentCreated", OPERATOR, IN_APP, "Nouvel incident #{incidentId}",
                        "Incident #{incidentId} pour le patient {patientId}, priorite {severity}. Recherche d'ambulance en cours."),
                new NotificationTemplate("IncidentCreated", FAMILY, SMS, "Alerte Najda",
                        "Najda : une alerte a ete declenchee pour votre proche. Les secours sont prevenus, nous vous tenons informe."),
                new NotificationTemplate("IncidentCreated", FAMILY, IN_APP, "Alerte pour votre proche",
                        "Une alerte a ete declenchee (incident #{incidentId}). Les secours sont prevenus."),
                new NotificationTemplate("IncidentCancelled", FAMILY, IN_APP, "Alerte annulee",
                        "L'alerte de l'incident #{incidentId} a ete annulee : {reason}."),
                new NotificationTemplate("IncidentCancelled", OPERATOR, IN_APP, "Incident #{incidentId} annule",
                        "Incident #{incidentId} annule : {reason}."),
                new NotificationTemplate("IncidentClosed", FAMILY, IN_APP, "Intervention terminee",
                        "L'intervention pour votre proche (incident #{incidentId}) est terminee."),
                // Ambulance & Dispatch
                new NotificationTemplate("AmbulanceAssigned", FAMILY, SMS, "Ambulance en route",
                        "Najda : une ambulance ({plateNumber}) est en route vers votre proche. Arrivee estimee dans {eta} min."),
                new NotificationTemplate("AmbulanceAssigned", FAMILY, IN_APP, "Ambulance en route",
                        "Ambulance {plateNumber} en route, arrivee estimee dans {eta} min. Destination : {hospitalName}."),
                new NotificationTemplate("AmbulanceAssigned", PARAMEDIC, PUSH, "Nouvelle mission",
                        "Nouvelle mission : incident #{incidentId}, patient {patientId}. Destination : {hospitalName}."),
                new NotificationTemplate("AmbulanceAssigned", HOSPITAL, IN_APP, "Patient en approche",
                        "Patient {patientId} (incident #{incidentId}) attendu dans votre service d'urgences."),
                new NotificationTemplate("NoAmbulanceAvailable", OPERATOR, IN_APP, "Aucune ambulance disponible",
                        "Aucune ambulance disponible pour l'incident #{incidentId} : affectation manuelle necessaire."),
                new NotificationTemplate("AmbulanceOnSite", FAMILY, IN_APP, "Ambulance arrivee",
                        "L'ambulance est arrivee aupres de votre proche."),
                new NotificationTemplate("PatientDelivered", FAMILY, SMS, "Arrivee a l'hopital",
                        "Najda : votre proche est arrive a l'hopital {hospitalName}."),
                new NotificationTemplate("PatientDelivered", HOSPITAL, IN_APP, "Patient arrive",
                        "Le patient {patientId} (incident #{incidentId}) est arrive aux urgences."),
                // Live Tracking
                new NotificationTemplate("EtaUpdated", FAMILY, IN_APP, "Nouvelle heure d'arrivee",
                        "Nouvelle heure d'arrivee estimee de l'ambulance : {eta} min."),
                new NotificationTemplate("EtaUpdated", HOSPITAL, IN_APP, "Heure d'arrivee mise a jour",
                        "Incident #{incidentId} : arrivee estimee dans {eta} min.")
        );
        templateRepository.saveAll(defaults);
        log.info("{} modeles de notification crees", defaults.size());
    }
}
