/** Modèles de l'Emergency (Incident) Service (mêmes champs que les réponses JSON de l'API) */

export type IncidentStatus =
  | 'OPEN' | 'WAITING_AMBULANCE' | 'DISPATCHED' | 'ON_SITE' | 'TRANSPORTING' | 'AT_HOSPITAL' | 'CLOSED' | 'CANCELLED';
export type Priority = 'LOW' | 'MEDIUM' | 'HIGH' | 'CRITICAL';
export type AlertSource = 'FALL' | 'VITAL_SIGN' | 'SOS' | 'OPERATOR';
export type AlertStatus = 'PENDING' | 'CONFIRMED' | 'CANCELLED' | 'MERGED';

/** Position de l'ambulance renvoyée par le Live Tracking Service (via l'incident) */
export interface AmbulanceLocation {
  ambulanceId: string;
  latitude: number | null;
  longitude: number | null;
  speed: number | null;
  estimatedEtaSeconds: number | null;
  updatedAt: string | null;
}

export interface Incident {
  id: number;
  patientId: number;
  alertId: number | null;
  status: IncidentStatus;
  priority: Priority;
  reason: string;
  latitude: number | null;
  longitude: number | null;
  medicalRecordAvailable: boolean;
  bloodType: string | null;
  allergies: string | null;
  medicalNotes: string | null;
  ambulanceId: number | null;
  hospitalId: number | null;
  etaMinutes: number | null;
  createdAt: string;
  updatedAt: string;
  closedAt: string | null;
  ambulanceLocation: AmbulanceLocation | null;
}

export interface CreateIncidentRequest {
  patientId: number;
  priority: Priority;
  reason: string;
  latitude: number | null;
  longitude: number | null;
}

export interface Alert {
  id: number;
  patientId: number;
  deviceId: string | null;
  source: AlertSource;
  severity: Priority;
  details: string | null;
  latitude: number | null;
  longitude: number | null;
  status: AlertStatus;
  createdAt: string;
  expiresAt: string;
  incidentId: number | null;
}

export interface StatusHistory {
  fromStatus: IncidentStatus | null;
  toStatus: IncidentStatus;
  reason: string | null;
  changedBy: string | null;
  changedAt: string;
}

/** Mission du Dispatch Service (Meriem) : seuls les champs affichés sont déclarés */
export interface DispatchMission {
  id: number;
  incidentId: number | null;
  status: string;
  ambulance: { id: number; plateNumber: string; type: string; latitude: number | null; longitude: number | null } | null;
  hospital: { id: number; name: string; latitude: number | null; longitude: number | null } | null;
  distanceToPatientKm: number | null;
  etaToPatientMinutes: number | null;
  distanceToHospitalKm: number | null;
  etaToHospitalMinutes: number | null;
}

/** Ambulance disponible (Dispatch Service), proposée pour une affectation manuelle */
export interface AvailableAmbulance {
  id: number;
  plateNumber: string;
  type: string;
  baseName: string | null;
}

/** Statuts pour lesquels l'incident est encore en cours */
export const ACTIVE_STATUSES: IncidentStatus[] = [
  'OPEN', 'WAITING_AMBULANCE', 'DISPATCHED', 'ON_SITE', 'TRANSPORTING', 'AT_HOSPITAL',
];

/** Étapes normales d'une intervention, dans l'ordre (frise de la page détail) */
export const LIFECYCLE: IncidentStatus[] = ['OPEN', 'DISPATCHED', 'ON_SITE', 'TRANSPORTING', 'AT_HOSPITAL', 'CLOSED'];

/** Mêmes règles que IncidentStatus.canMoveTo côté service */
export const canCancel = (s: IncidentStatus) => s === 'OPEN' || s === 'WAITING_AMBULANCE' || s === 'DISPATCHED';
export const canClose = (s: IncidentStatus) => s === 'ON_SITE' || s === 'AT_HOSPITAL';
/** Incident encore sans ambulance : l'opérateur peut en affecter une à la main */
export const needsAmbulance = (s: IncidentStatus) => s === 'OPEN' || s === 'WAITING_AMBULANCE';

export const STATUS_LABELS: Record<IncidentStatus, string> = {
  OPEN: 'Ouvert',
  WAITING_AMBULANCE: 'En attente d\'ambulance',
  DISPATCHED: 'Ambulance en route',
  ON_SITE: 'Équipe sur place',
  TRANSPORTING: 'Transport vers l\'hôpital',
  AT_HOSPITAL: 'Arrivé à l\'hôpital',
  CLOSED: 'Clôturé',
  CANCELLED: 'Annulé',
};

export const PRIORITY_LABELS: Record<Priority, string> = {
  LOW: 'Faible',
  MEDIUM: 'Moyenne',
  HIGH: 'Élevée',
  CRITICAL: 'Critique',
};

export const SOURCE_LABELS: Record<AlertSource, string> = {
  FALL: 'Chute détectée',
  VITAL_SIGN: 'Signe vital anormal',
  SOS: 'SOS manuel',
  OPERATOR: 'Saisie opérateur',
};

export const SOURCE_ICONS: Record<AlertSource, string> = {
  FALL: 'personal_injury',
  VITAL_SIGN: 'monitor_heart',
  SOS: 'sos',
  OPERATOR: 'support_agent',
};

/** Position par défaut du formulaire (Tunis) */
export const DEFAULT_POSITION = { latitude: 36.8065, longitude: 10.1815 };
