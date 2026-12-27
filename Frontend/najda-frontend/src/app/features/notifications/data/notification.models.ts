/** Modèles du Notification Service (mêmes champs que les réponses JSON de l'API) */

export type RecipientRole = 'FAMILY' | 'OPERATOR' | 'PARAMEDIC' | 'HOSPITAL';
export type Channel = 'IN_APP' | 'PUSH' | 'SMS' | 'EMAIL';
export type DeliveryStatus = 'PENDING' | 'SENT' | 'RETRYING' | 'FAILED';

/** Nommé NajdaNotification pour ne pas masquer le type Notification du navigateur */
export interface NajdaNotification {
  id: string;
  sourceEventId: string;
  eventType: string;
  incidentId: number | null;
  patientId: number | null;
  recipientRole: RecipientRole;
  channel: Channel;
  title: string;
  message: string;
  status: DeliveryStatus;
  attempts: number;
  read: boolean;
  lastError: string | null;
  createdAt: string;
  sentAt: string | null;
}

export interface NotificationFilter {
  patientId?: number;
  recipientRole?: RecipientRole;
  unreadOnly?: boolean;
}

export const ROLE_LABELS: Record<RecipientRole, string> = {
  FAMILY: 'Famille',
  OPERATOR: 'Opérateur',
  PARAMEDIC: 'Ambulancier',
  HOSPITAL: 'Hôpital',
};

export const CHANNEL_LABELS: Record<Channel, string> = {
  IN_APP: 'Application',
  PUSH: 'Push',
  SMS: 'SMS',
  EMAIL: 'E-mail',
};

export const CHANNEL_ICONS: Record<Channel, string> = {
  IN_APP: 'notifications',
  PUSH: 'phone_iphone',
  SMS: 'sms',
  EMAIL: 'mail',
};

export const DELIVERY_LABELS: Record<DeliveryStatus, string> = {
  PENDING: 'En attente',
  SENT: 'Envoyée',
  RETRYING: 'Nouvel essai',
  FAILED: 'Échec',
};
