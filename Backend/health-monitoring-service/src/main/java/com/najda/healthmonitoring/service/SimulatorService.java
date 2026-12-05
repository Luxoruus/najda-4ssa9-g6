package com.najda.healthmonitoring.service;

import com.najda.healthmonitoring.dto.MeasurementRequest;
import com.najda.healthmonitoring.dto.SimulationRequest;
import com.najda.healthmonitoring.dto.SimulationStatus;
import com.najda.healthmonitoring.entity.Device;
import com.najda.healthmonitoring.entity.SimulationScenario;
import com.najda.healthmonitoring.exception.BadRequestException;
import com.najda.healthmonitoring.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Simulateur de montre connectée : envoie une mesure à intervalle régulier pour un appareil,
 * en passant par le même traitement qu'une vraie mesure (enregistrement + détection + RabbitMQ).
 * Chaque mesure contient une position GPS, nécessaire au service Incident puis au Dispatch.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class SimulatorService {

    /** Centre de Tunis, utilisé si aucune position n'est fournie */
    private static final double DEFAULT_LATITUDE = 36.8065;
    private static final double DEFAULT_LONGITUDE = 10.1815;
    private static final int DEFAULT_INTERVAL_SECONDS = 5;

    private final DeviceService deviceService;
    private final MeasurementService measurementService;
    private final TaskScheduler taskScheduler;

    private final Map<String, RunningSimulation> simulations = new ConcurrentHashMap<>();

    /** Démarre (ou redémarre avec un nouveau scénario) la simulation d'un appareil */
    public SimulationStatus start(SimulationRequest request) {
        Device device = deviceService.findById(request.deviceId());
        if (!device.isActive()) {
            throw new BadRequestException("L'appareil " + device.getId() + " est désactivé");
        }
        stopIfRunning(device.getId());

        RunningSimulation simulation = new RunningSimulation(
                device.getId(),
                device.getPatientId(),
                request.scenario() != null ? request.scenario() : SimulationScenario.NORMAL,
                request.intervalSeconds() != null ? request.intervalSeconds() : DEFAULT_INTERVAL_SECONDS,
                request.latitude() != null ? request.latitude() : DEFAULT_LATITUDE,
                request.longitude() != null ? request.longitude() : DEFAULT_LONGITUDE,
                Instant.now());
        simulation.future = taskScheduler.scheduleAtFixedRate(
                () -> tick(simulation), Duration.ofSeconds(simulation.intervalSeconds));
        simulations.put(device.getId(), simulation);
        log.info("Simulation {} démarrée pour l'appareil {}", simulation.scenario, device.getId());
        return simulation.toStatus();
    }

    public void stop(String deviceId) {
        if (!stopIfRunning(deviceId)) {
            throw new ResourceNotFoundException("Aucune simulation en cours pour l'appareil " + deviceId);
        }
    }

    public List<SimulationStatus> findAll() {
        return simulations.values().stream().map(RunningSimulation::toStatus).toList();
    }

    private boolean stopIfRunning(String deviceId) {
        RunningSimulation previous = simulations.remove(deviceId);
        if (previous == null) {
            return false;
        }
        previous.future.cancel(false);
        log.info("Simulation arrêtée pour l'appareil {}", deviceId);
        return true;
    }

    /** Une mesure simulée ; une erreur n'arrête pas la simulation, sauf si l'appareil n'est plus utilisable */
    private void tick(RunningSimulation simulation) {
        try {
            measurementService.create(nextMeasurement(simulation));
            simulation.sent.incrementAndGet();
        } catch (ResourceNotFoundException | BadRequestException ex) {
            log.warn("Simulation arrêtée pour l'appareil {} : {}", simulation.deviceId, ex.getMessage());
            stopIfRunning(simulation.deviceId);
        } catch (RuntimeException ex) {
            log.warn("Mesure simulée non enregistrée pour l'appareil {} : {}", simulation.deviceId, ex.getMessage());
        }
    }

    private MeasurementRequest nextMeasurement(RunningSimulation simulation) {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        int heartRate = random.nextInt(65, 86);
        int spo2 = random.nextInt(95, 100);
        double temperature = round(random.nextDouble(36.4, 37.2), 1);
        double acceleration = round(random.nextDouble(0.9, 1.2), 2);
        boolean fall = false;

        switch (simulation.scenario) {
            case FALL -> {
                // une seule chute, au premier envoi
                if (simulation.sent.get() == 0) {
                    acceleration = round(random.nextDouble(3.2, 4.5), 2);
                    fall = true;
                }
            }
            case LOW_SPO2 -> spo2 = random.nextInt(85, 90);
            case HIGH_HEART_RATE -> heartRate = random.nextInt(130, 151);
            case NORMAL -> { }
        }

        // petite variation autour de la position (quelques mètres)
        double latitude = round(simulation.latitude + random.nextDouble(-0.0002, 0.0002), 6);
        double longitude = round(simulation.longitude + random.nextDouble(-0.0002, 0.0002), 6);

        return new MeasurementRequest(simulation.deviceId, Instant.now().truncatedTo(ChronoUnit.MILLIS),
                heartRate, spo2, temperature, acceleration, fall, latitude, longitude);
    }

    private static double round(double value, int decimals) {
        double factor = Math.pow(10, decimals);
        return Math.round(value * factor) / factor;
    }

    private static final class RunningSimulation {
        private final String deviceId;
        private final Long patientId;
        private final SimulationScenario scenario;
        private final int intervalSeconds;
        private final double latitude;
        private final double longitude;
        private final Instant startedAt;
        private final AtomicLong sent = new AtomicLong();
        private ScheduledFuture<?> future;

        private RunningSimulation(String deviceId, Long patientId, SimulationScenario scenario, int intervalSeconds,
                                  double latitude, double longitude, Instant startedAt) {
            this.deviceId = deviceId;
            this.patientId = patientId;
            this.scenario = scenario;
            this.intervalSeconds = intervalSeconds;
            this.latitude = latitude;
            this.longitude = longitude;
            this.startedAt = startedAt;
        }

        private SimulationStatus toStatus() {
            return new SimulationStatus(deviceId, patientId, scenario, intervalSeconds,
                    latitude, longitude, startedAt, sent.get());
        }
    }
}
