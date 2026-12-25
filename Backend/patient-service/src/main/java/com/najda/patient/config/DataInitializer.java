package com.najda.patient.config;

import com.najda.patient.entity.ContactUrgence;
import com.najda.patient.entity.DossierMedical;
import com.najda.patient.entity.Patient;
import com.najda.patient.repository.ContactUrgenceRepository;
import com.najda.patient.repository.DossierMedicalRepository;
import com.najda.patient.repository.PatientRepository;
import com.najda.patient.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

/**
 * Données de démonstration, créées au démarrage si la base est vide.
 * Les ids 1 à 3 sont ceux qu'attendent les autres services :
 * - Keycloak : les comptes "personne" et "famille" ont l'attribut patient_id = 1 ;
 * - Ambulance & Dispatch : missions de démonstration pour Mongi Sghari (1) et Fatma Belhaj (2) ;
 * - Hospital : arrivées de démonstration des patients 1, 2 et 3 (Habib Trabelsi, malaise).
 * Désactivable avec SEED_DATA_ENABLED=false (même interrupteur que Dispatch).
 */
@Component
@ConditionalOnProperty(name = "najda.seed-data.enabled", havingValue = "true")
public class DataInitializer implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DataInitializer.class);

    private final UserRepository userRepository;
    private final PatientRepository patientRepository;
    private final DossierMedicalRepository dossierMedicalRepository;
    private final ContactUrgenceRepository contactUrgenceRepository;
    private final PasswordEncoder passwordEncoder;
    private final JdbcTemplate jdbcTemplate;

    public DataInitializer(UserRepository userRepository, PatientRepository patientRepository,
                           DossierMedicalRepository dossierMedicalRepository,
                           ContactUrgenceRepository contactUrgenceRepository,
                           PasswordEncoder passwordEncoder, JdbcTemplate jdbcTemplate) {
        this.userRepository = userRepository;
        this.patientRepository = patientRepository;
        this.dossierMedicalRepository = dossierMedicalRepository;
        this.contactUrgenceRepository = contactUrgenceRepository;
        this.passwordEncoder = passwordEncoder;
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    @Transactional
    public void run(String... args) {
        if (userRepository.count() > 0 || patientRepository.count() > 0) {
            log.info("Données de démonstration : la base contient déjà des données, rien n'est ajouté");
            return;
        }

        // Les comptes sont insérés avec un id fixé (1 à 3) : JPA ne le permet pas avec @GeneratedValue.
        String motDePasse = passwordEncoder.encode("najda2026");
        String insertUser = "INSERT INTO users (id, email, mot_de_passe, role) VALUES (?, ?, ?, ?)";
        jdbcTemplate.update(insertUser, 1L, "mongi.sghari@najda.test", motDePasse, "PATIENT");
        jdbcTemplate.update(insertUser, 2L, "fatma.belhaj@najda.test", motDePasse, "PATIENT");
        jdbcTemplate.update(insertUser, 3L, "habib.trabelsi@najda.test", motDePasse, "PATIENT");

        Patient mongi = patientRepository.save(new Patient(1L, "Sghari", "Mongi", LocalDate.of(1944, 3, 12),
                "+21698111222", "22 Avenue Jugurtha, Mutuelleville, Tunis"));
        Patient fatma = patientRepository.save(new Patient(2L, "Belhaj", "Fatma", LocalDate.of(1947, 9, 5),
                "+21697333444", "Rue Ibn Khaldoun, El Mourouj"));
        Patient habib = patientRepository.save(new Patient(3L, "Trabelsi", "Habib", LocalDate.of(1939, 11, 21),
                "+21622456789", "8 Rue de Marseille, Tunis"));

        DossierMedical dossier1 = new DossierMedical(1L);
        dossier1.setGroupeSanguin("O+");
        dossier1.setAllergies("Pénicilline");
        dossier1.setAntecedents("Hypertension artérielle");
        dossier1.setTraitements("Amlodipine 5 mg le matin");
        dossierMedicalRepository.save(dossier1);

        DossierMedical dossier2 = new DossierMedical(2L);
        dossier2.setGroupeSanguin("A+");
        dossier2.setAntecedents("Ostéoporose");
        dossier2.setTraitements("Calcium et vitamine D");
        dossierMedicalRepository.save(dossier2);

        DossierMedical dossier3 = new DossierMedical(3L);
        dossier3.setGroupeSanguin("B-");
        dossier3.setAllergies("Aspirine");
        dossier3.setAntecedents("Diabète de type 2, insuffisance cardiaque");
        dossier3.setTraitements("Metformine 500 mg matin et soir; Furosémide 40 mg");
        dossierMedicalRepository.save(dossier3);

        contactUrgenceRepository.save(new ContactUrgence(mongi, "Nour Sghari", "+21655123456", "Fille"));
        contactUrgenceRepository.save(new ContactUrgence(fatma, "Sami Belhaj", "+21622987654", "Fils"));
        contactUrgenceRepository.save(new ContactUrgence(habib, "Amel Trabelsi", "+21698234567", "Épouse"));

        log.info("Données de démonstration créées : patients 1 (Mongi Sghari), 2 (Fatma Belhaj) et 3 (Habib Trabelsi)");
    }
}
