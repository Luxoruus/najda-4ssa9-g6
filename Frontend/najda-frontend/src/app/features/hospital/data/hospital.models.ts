/** Modèles du Hospital Service (mêmes champs que les réponses JSON de l'API) */

export type ArrivalStatus = 'ANNOUNCED' | 'EN_ROUTE' | 'ARRIVED' | 'CANCELLED';

export interface Hospital {
  id: number;
  name: string;
  address: string;
  phone: string | null;
  latitude: number;
  longitude: number;
  emergencyService: boolean;
}

export interface EmergencyArrival {
  id: number;
  hospitalId: number;
  incidentId: number;
  patientId: number;
  dispatchId: number | null;
  ambulanceId: number | null;
  plateNumber: string | null;
  reason: string;
  etaMinutes: number | null;
  status: ArrivalStatus;
  /** Texte prêt à afficher, ex. « Pouls 128, SpO2 89 % » */
  lastVitalSigns: string | null;
  clinicalSuspicion: string | null;
  createdAt: string;
  updatedAt: string;
}

export const ARRIVAL_STATUS_LABELS: Record<ArrivalStatus, string> = {
  ANNOUNCED: 'Annoncé',
  EN_ROUTE: 'En route',
  ARRIVED: 'Arrivé',
  CANCELLED: 'Annulé',
};

export interface NextArrivalAction {
  status: ArrivalStatus;
  label: string;
  icon: string;
}

/** Étape suivante proposée à l'hôpital (null : statut final) */
export const NEXT_ARRIVAL_ACTION: Record<ArrivalStatus, NextArrivalAction | null> = {
  ANNOUNCED: { status: 'EN_ROUTE', label: 'En route', icon: 'ambulance' },
  EN_ROUTE: { status: 'ARRIVED', label: 'Arrivé', icon: 'where_to_vote' },
  ARRIVED: null,
  CANCELLED: null,
};

/** Arrivée encore attendue par l'hôpital (ni arrivée, ni annulée) */
export const isPendingArrival = (status: ArrivalStatus): boolean =>
  status === 'ANNOUNCED' || status === 'EN_ROUTE';

/** Lits d'un hôpital pour une spécialité */
export interface BedAvailability {
  id: number;
  hospitalId: number;
  specialtyCode: string;
  specialtyName: string;
  totalBeds: number;
  availableBeds: number;
  updatedAt: string;
}

export interface BedUpdateRequest {
  specialtyCode: string;
  availableBeds: number;
  /** Facultatif : absent, le service garde le total actuel */
  totalBeds?: number;
}

export type OccupancyLevel = 'low' | 'medium' | 'high';

/** Taux d'occupation en % (100 si la spécialité n'a aucun lit : rien n'est disponible) */
export const occupancyRate = (bed: BedAvailability): number =>
  bed.totalBeds > 0 ? Math.round(((bed.totalBeds - bed.availableBeds) / bed.totalBeds) * 100) : 100;

/** Vert sous 70 %, orange de 70 à 89 %, rouge à partir de 90 % */
export const occupancyLevel = (rate: number): OccupancyLevel =>
  rate >= 90 ? 'high' : rate >= 70 ? 'medium' : 'low';

export type EquipmentStatus = 'AVAILABLE' | 'IN_USE' | 'OUT_OF_SERVICE';

export interface Equipment {
  id: number;
  hospitalId: number;
  /** Code en majuscules, ex. DEFIBRILLATOR, SCANNER, VENTILATOR */
  type: string;
  name: string | null;
  status: EquipmentStatus;
  updatedAt: string;
}

export const EQUIPMENT_STATUS_LABELS: Record<EquipmentStatus, string> = {
  AVAILABLE: 'Disponible',
  IN_USE: 'En utilisation',
  OUT_OF_SERVICE: 'Hors service',
};
