/** Modèles de l'Ambulance & Dispatch Service (alignés sur les DTOs Spring Boot) */

export type AmbulanceStatus = 'AVAILABLE' | 'BUSY' | 'OFFLINE';
export type AmbulanceType = 'BASIC' | 'MEDICALIZED';
export type CrewMemberRole = 'DRIVER' | 'PARAMEDIC' | 'DOCTOR';
export type DispatchStatus =
  | 'ASSIGNED'
  | 'EN_ROUTE'
  | 'ON_SITE'
  | 'TRANSPORTING'
  | 'AT_HOSPITAL'
  | 'COMPLETED'
  | 'CANCELLED';
export type SeverityLevel = 'LOW' | 'MEDIUM' | 'HIGH' | 'CRITICAL';
export type RouteLeg = 'TO_PATIENT' | 'TO_HOSPITAL';

export interface CrewMember {
  id: number;
  fullName: string;
  role: CrewMemberRole;
  phone: string | null;
  keycloakUserId: string | null;
}

export interface CrewSummary {
  id: number;
  name: string;
  active: boolean;
  members: CrewMember[];
}

export interface Ambulance {
  id: number;
  plateNumber: string;
  type: AmbulanceType;
  status: AmbulanceStatus;
  baseName: string;
  latitude: number | null;
  longitude: number | null;
  lastPositionAt: string | null;
  crew: CrewSummary | null;
}

export interface AmbulanceRequest {
  plateNumber: string;
  type: AmbulanceType;
  status?: AmbulanceStatus;
  baseName: string;
  latitude: number;
  longitude: number;
  crewId?: number | null;
}

export interface NearestAmbulance {
  id: number;
  plateNumber: string;
  type: AmbulanceType;
  status: AmbulanceStatus;
  baseName: string;
  latitude: number;
  longitude: number;
  hasActiveCrew: boolean;
  distanceKm: number;
  etaMinutes: number;
}

export interface Crew {
  id: number;
  name: string;
  ambulanceId: number | null;
  ambulancePlateNumber: string | null;
  shiftStart: string | null;
  shiftEnd: string | null;
  active: boolean;
  members: CrewMember[];
}

export interface CrewMemberRequest {
  fullName: string;
  role: CrewMemberRole;
  phone?: string | null;
  keycloakUserId?: string | null;
}

export interface CrewRequest {
  name: string;
  ambulanceId?: number | null;
  shiftStart?: string | null;
  shiftEnd?: string | null;
  active?: boolean;
  members: CrewMemberRequest[];
}

export interface RouteItem {
  id: number;
  leg: RouteLeg;
  originLat: number;
  originLng: number;
  destinationLat: number;
  destinationLng: number;
  distanceKm: number;
  durationMinutes: number;
  currentLeg: boolean;
}

export interface PatientSummary {
  id: number;
  fullName: string | null;
  phone: string | null;
  address: string | null;
  medicalNotes: string | null;
}

export interface AmbulanceSummary {
  id: number;
  plateNumber: string;
  type: AmbulanceType;
  status: AmbulanceStatus;
  latitude: number | null;
  longitude: number | null;
}

export interface HospitalSummary {
  id: number;
  name: string;
  latitude: number | null;
  longitude: number | null;
}

export interface Dispatch {
  id: number;
  patientId: number;
  incidentId: number | null;
  status: DispatchStatus;
  severity: SeverityLevel;
  requiredType: AmbulanceType;
  requiredSpecialty: string | null;
  pickupLat: number;
  pickupLng: number;
  patient: PatientSummary;
  ambulance: AmbulanceSummary | null;
  hospital: HospitalSummary | null;
  distanceToPatientKm: number | null;
  etaToPatientMinutes: number | null;
  distanceToHospitalKm: number | null;
  etaToHospitalMinutes: number | null;
  assignedAt: string;
  enRouteAt: string | null;
  onSiteAt: string | null;
  transportingAt: string | null;
  atHospitalAt: string | null;
  completedAt: string | null;
  cancelledAt: string | null;
  cancelReason: string | null;
  routes: RouteItem[];
}

export interface AutoDispatchRequest {
  patientId: number;
  incidentId?: number | null;
  pickupLat: number;
  pickupLng: number;
  patientAddress?: string | null;
  severity?: SeverityLevel;
  requiredType?: AmbulanceType | null;
  requiredSpecialty?: string | null;
  hospitalId?: number | null;
}

export interface ManualDispatchRequest {
  patientId: number;
  ambulanceId: number;
  incidentId?: number | null;
  pickupLat: number;
  pickupLng: number;
  patientAddress?: string | null;
  severity?: SeverityLevel;
  requiredSpecialty?: string | null;
  hospitalId?: number | null;
}

export interface LiveTrackingLocationRequest {
  latitude: number;
  longitude: number;
  speed?: number;
  heading?: number;
}

export interface LiveTrackingLocationResponse {
  ambulanceId: string;
  latitude: number;
  longitude: number;
  speed: number;
  heading: number;
  destinationId: string | null;
  activeIncidentId: string | null;
  activeDispatchId: string | null;
  estimatedEtaSeconds: number | null;
  trackingActive: boolean;
  lastUpdatedAt: string;
}

export interface DispatchStats {
  totalAmbulances: number;
  availableAmbulances: number;
  busyAmbulances: number;
  offlineAmbulances: number;
  totalDispatches: number;
  activeDispatches: number;
  completedDispatches: number;
  cancelledDispatches: number;
  averageEtaToPatientMinutes: number;
  averageMissionDurationMinutes: number;
  dispatchesByStatus: Partial<Record<DispatchStatus, number>>;
}

export const DISPATCH_STATUS_LABELS: Record<DispatchStatus, string> = {
  ASSIGNED: 'Assignée',
  EN_ROUTE: 'En route',
  ON_SITE: 'Sur place',
  TRANSPORTING: 'Transport hôpital',
  AT_HOSPITAL: 'À l\'hôpital',
  COMPLETED: 'Terminée',
  CANCELLED: 'Annulée',
};

export const AMBULANCE_STATUS_LABELS: Record<AmbulanceStatus, string> = {
  AVAILABLE: 'Disponible',
  BUSY: 'En mission',
  OFFLINE: 'Hors service',
};

export const AMBULANCE_TYPE_LABELS: Record<AmbulanceType, string> = {
  BASIC: 'Standard',
  MEDICALIZED: 'Médicalisée',
};

export const ROLE_LABELS: Record<CrewMemberRole, string> = {
  DRIVER: 'Chauffeur',
  PARAMEDIC: 'Ambulancier',
  DOCTOR: 'Médecin',
};

export const SEVERITY_LABELS: Record<SeverityLevel, string> = {
  LOW: 'Faible',
  MEDIUM: 'Modérée',
  HIGH: 'Élevée',
  CRITICAL: 'Critique',
};

export const DISPATCH_LIFECYCLE: DispatchStatus[] = [
  'ASSIGNED',
  'EN_ROUTE',
  'ON_SITE',
  'TRANSPORTING',
  'AT_HOSPITAL',
  'COMPLETED',
];

export interface NextDispatchAction {
  status: DispatchStatus;
  label: string;
  icon: string;
}

/** Transitions autorisées par DispatchStatus.canTransitionTo côté backend */
export const NEXT_DISPATCH_ACTIONS: Record<DispatchStatus, NextDispatchAction[]> = {
  ASSIGNED: [
    { status: 'EN_ROUTE', label: 'Partir en route', icon: 'directions_car' },
    { status: 'ON_SITE', label: 'Arrivé sur place', icon: 'location_on' },
  ],
  EN_ROUTE: [{ status: 'ON_SITE', label: 'Arrivé sur place', icon: 'location_on' }],
  ON_SITE: [
    { status: 'TRANSPORTING', label: 'Démarrer transport hôpital', icon: 'local_hospital' },
    { status: 'COMPLETED', label: 'Clôturer sur place', icon: 'task_alt' },
  ],
  TRANSPORTING: [{ status: 'AT_HOSPITAL', label: 'Arrivé à l\'hôpital', icon: 'emergency' }],
  AT_HOSPITAL: [{ status: 'COMPLETED', label: 'Clôturer la mission', icon: 'task_alt' }],
  COMPLETED: [],
  CANCELLED: [],
};

export const isActiveDispatch = (status: DispatchStatus): boolean =>
  status !== 'COMPLETED' && status !== 'CANCELLED';

/** Position par défaut (Bab Saadoun, Tunis) */
export const DEFAULT_TUNIS_POSITION = { latitude: 36.8065, longitude: 10.158 };
