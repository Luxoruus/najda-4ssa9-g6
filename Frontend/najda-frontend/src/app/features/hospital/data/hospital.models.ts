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
