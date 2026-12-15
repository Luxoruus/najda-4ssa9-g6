/** Modèles du Health Monitoring Service (mêmes champs que les réponses JSON de l'API) */

export type DeviceType = 'SMARTWATCH' | 'SENSOR' | 'SIMULATOR';
export type AnomalyType = 'FALL' | 'VITAL_SIGN' | 'SOS';
export type Severity = 'LOW' | 'MEDIUM' | 'HIGH' | 'CRITICAL';
export type PublishStatus = 'PENDING_PUBLISH' | 'PUBLISHED';
export type SimulationScenario = 'NORMAL' | 'FALL' | 'LOW_SPO2' | 'HIGH_HEART_RATE';

export interface Device {
  id: string;
  serialNumber: string;
  patientId: number;
  type: DeviceType;
  active: boolean;
  registeredAt: string;
  lastSeenAt: string | null;
}

export interface DeviceRequest {
  serialNumber: string;
  patientId: number;
  type: DeviceType;
}

export interface Measurement {
  id: string;
  deviceId: string;
  patientId: number;
  timestamp: string;
  heartRate: number | null;
  spo2: number | null;
  temperature: number | null;
  acceleration: number | null;
  fallDetected: boolean;
  latitude: number | null;
  longitude: number | null;
  receivedAt: string;
}

export interface Anomaly {
  id: string;
  patientId: number;
  deviceId: string;
  measurementId: string | null;
  type: AnomalyType;
  severity: Severity;
  details: string;
  latitude: number | null;
  longitude: number | null;
  detectedAt: string;
  publishStatus: PublishStatus;
}

export interface VitalThreshold {
  patientId: number;
  minHeartRate: number;
  maxHeartRate: number;
  minSpo2: number;
  minTemperature: number;
  maxTemperature: number;
  updatedAt?: string;
  /** false : seuils par défaut (la personne n'a pas de seuils personnalisés) */
  custom?: boolean;
}

export type ThresholdRequest = Omit<VitalThreshold, 'patientId' | 'updatedAt' | 'custom'>;

export interface SimulationStatus {
  deviceId: string;
  patientId: number;
  scenario: SimulationScenario;
  intervalSeconds: number;
  latitude: number;
  longitude: number;
  startedAt: string;
  measurementsSent: number;
}

/** Libellés français affichés dans les écrans */
export const ANOMALY_LABELS: Record<AnomalyType, string> = {
  FALL: 'Chute',
  VITAL_SIGN: 'Signe vital anormal',
  SOS: 'SOS manuel',
};

export const ANOMALY_ICONS: Record<AnomalyType, string> = {
  FALL: 'personal_injury',
  VITAL_SIGN: 'monitor_heart',
  SOS: 'sos',
};

export const SEVERITY_LABELS: Record<Severity, string> = {
  LOW: 'Faible',
  MEDIUM: 'Moyenne',
  HIGH: 'Élevée',
  CRITICAL: 'Critique',
};

export const DEVICE_TYPE_LABELS: Record<DeviceType, string> = {
  SMARTWATCH: 'Montre',
  SENSOR: 'Capteur',
  SIMULATOR: 'Simulateur',
};

export const SCENARIO_LABELS: Record<SimulationScenario, string> = {
  NORMAL: 'Constantes normales',
  FALL: 'Chute détectée',
  LOW_SPO2: 'SpO2 basse',
  HIGH_HEART_RATE: 'Pouls élevé',
};

/** Seuils utilisés par le service quand le patient n'en a pas (DetectionService) */
export const DEFAULT_THRESHOLDS: ThresholdRequest = {
  minHeartRate: 50,
  maxHeartRate: 120,
  minSpo2: 92,
  minTemperature: 35.5,
  maxTemperature: 38.5,
};

/** Au-delà de ce délai sans mesure, la montre est considérée hors ligne (les valeurs affichées sont anciennes) */
export const DEVICE_OFFLINE_AFTER_MS = 2 * 60_000;

/** « il y a 4 s », « il y a 12 min »… */
export function timeAgo(date: string | Date | null | undefined, now = Date.now()): string {
  if (!date) {
    return 'jamais';
  }
  const seconds = Math.max(0, Math.round((now - new Date(date).getTime()) / 1000));
  if (seconds < 60) {
    return `il y a ${seconds} s`;
  }
  if (seconds < 3600) {
    return `il y a ${Math.round(seconds / 60)} min`;
  }
  if (seconds < 86_400) {
    return `il y a ${Math.round(seconds / 3600)} h`;
  }
  return `il y a ${Math.round(seconds / 86_400)} j`;
}
