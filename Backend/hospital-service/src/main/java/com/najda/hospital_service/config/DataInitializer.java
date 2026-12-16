package com.najda.hospital_service.config;

import com.najda.hospital_service.entity.Hospital;
import com.najda.hospital_service.repository.HospitalRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Insère des hôpitaux de départ au démarrage de l'application,
 * uniquement si la table "hospitals" est vide (pas de doublons à chaque redémarrage).
 */
@Component
@RequiredArgsConstructor
public class DataInitializer implements CommandLineRunner {

    private final HospitalRepository hospitalRepository;

    @Override
    public void run(String... args) {
        // Si la table contient déjà des données, on ne fait rien
        if (hospitalRepository.count() > 0) {
            return;
        }

        // Les 4 hôpitaux de départ, dans cet ordre (tous avec service d'urgences)
        List<Hospital> hospitals = List.of(
                new Hospital(null, "CHU Charles Nicolle", "Boulevard du 9 Avril, Tunis",
                        "+216 71 578 000", 36.7986, 10.1583, true),
                new Hospital(null, "CHU La Rabta (Cardiologie & Urgences)", "Jebbari, Tunis",
                        "+216 71 578 800", 36.8033, 10.1530, true),
                new Hospital(null, "CHU Mongi Slim", "Sidi Daoud, La Marsa",
                        "+216 71 764 322", 36.8825, 10.3125, true),
                new Hospital(null, "Centre de Traumatologie et des Grands Brûlés", "Ben Arous",
                        "+216 71 388 000", 36.7460, 10.2280, true)
        );

        // saveAll respecte l'ordre de la liste -> ids 1, 2, 3, 4 sur une table neuve
        hospitalRepository.saveAll(hospitals);
    }
}
