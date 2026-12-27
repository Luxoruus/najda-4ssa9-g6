/** Modèles du Live Tracking Service (mêmes champs que les réponses JSON de l'API et du WebSocket) */

export type TargetType = 'PATIENT' | 'HOSPITAL';

export interface LatLng {
  latitude: number;
  longitude: number;
}

/** GET / PUT /api/v1/tracking/ambulances/{id}/location */
export interface AmbulanceLocation {
  ambulanceId: string;
  latitude: number | null;
  longitude: number | null;
  /** en mètres par seconde */
  speed: number;
  heading: number;
  destinationId: string | null;
  activeIncidentId: string | null;
  activeDispatchId: string | null;
  estimatedEtaSeconds: number | null;
  trackingActive: boolean;
  lastUpdatedAt: string | null;
  // champs absents d'une ancienne version du service
  targetType?: TargetType | null;
  destinationLatitude?: number | null;
  destinationLongitude?: number | null;
  arrivalNotified?: boolean | null;
}

export interface NearestAmbulance {
  ambulanceId: string;
  latitude: number;
  longitude: number;
  distanceInMeters: number;
  speed: number;
  heading: number;
  trackingActive: boolean;
  lastUpdatedAt: string | null;
}

export interface RouteRequest {
  incidentId?: string | null;
  ambulanceId?: string | null;
  origin: LatLng;
  destination: LatLng;
}

export interface RouteResponse {
  routeId: string;
  pathPoints: LatLng[];
  distanceInMeters: number;
  estimatedTimeInSeconds: number;
  provider: string;
}

export interface SimulationRequest {
  ambulanceId: string;
  incidentId: string | null;
  origin: LatLng;
  destination: LatLng;
  stepIntervalMs: number;
  speedMps: number;
  targetType: TargetType;
}

export interface LocationUpdate extends LatLng {
  speed: number;
  heading: number;
}

/** Message reçu sur /ws/v1/tracking/live/{entityId} */
export interface TrackingMessage {
  messageType: 'CONNECTED' | 'LOCATION_UPDATE' | 'ETA_UPDATED' | 'ARRIVED';
  entityType: 'AMBULANCE' | 'PATIENT' | 'SYSTEM';
  entityId: string;
  incidentId: string | null;
  dispatchId: string | null;
  latitude: number | null;
  longitude: number | null;
  speed: number | null;
  heading: number | null;
  estimatedEtaSeconds: number | null;
  arrived: boolean | null;
  occurredAt: string;
  targetType?: TargetType | null;
  destinationLatitude?: number | null;
  destinationLongitude?: number | null;
  arrivalNotified?: boolean | null;
}

export type ConnectionStatus = 'CONNECTING' | 'CONNECTED' | 'RECONNECTING';

export type AmbulanceActivity = 'MISSION' | 'ARRIVED' | 'IDLE';

export const ACTIVITY_LABELS: Record<AmbulanceActivity, string> = {
  MISSION: 'En mission',
  ARRIVED: 'Arrivée',
  IDLE: 'Libre',
};

export const LEG_LABELS: Record<TargetType, string> = {
  PATIENT: 'Vers le patient',
  HOSPITAL: 'Vers l\'hôpital',
};

export const TUNIS_CENTER: LatLng = { latitude: 36.8065, longitude: 10.1815 };

/** Point par défaut de l'envoi GPS manuel : à plus de 300 m des itinéraires de démonstration */
export const MANUAL_GPS_DEFAULT: LatLng = { latitude: 36.8245, longitude: 10.172 };

/** Distance à la destination sous laquelle le service déclare l'arrivée */
export const ARRIVAL_RADIUS_M = 50;

export interface Place extends LatLng {
  key: string;
  label: string;
}

/**
 * Lieux de démonstration. Les coordonnées sont des points d'une chaussée OpenStreetMap (service
 * « nearest » d'OSRM) : l'itinéraire se termine ainsi bien dans les 50 m qui déclenchent l'arrivée.
 */
export const PATIENT_PLACES: Place[] = [
  { key: 'bourguiba', label: 'Avenue Habib Bourguiba', latitude: 36.799999, longitude: 10.185 },
  { key: 'mohamed-v', label: 'Avenue Mohamed V', latitude: 36.809934, longitude: 10.184865 },
  { key: 'liberte', label: 'Avenue de la Liberté', latitude: 36.813032, longitude: 10.179362 },
  { key: 'bab-saadoun', label: 'Bab Saadoun', latitude: 36.808856, longitude: 10.159733 },
];

export const HOSPITAL_PLACES: Place[] = [
  { key: 'charles-nicolle', label: 'Hôpital Charles Nicolle', latitude: 36.801444, longitude: 10.164316 },
  { key: 'rabta', label: 'Hôpital La Rabta', latitude: 36.809466, longitude: 10.154493 },
];
