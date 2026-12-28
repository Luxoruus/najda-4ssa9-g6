/** État de la flotte : fonctions pures qui fusionnent les réponses REST et les messages WebSocket */
import { AmbulanceActivity, AmbulanceLocation, LatLng, TargetType, TrackingMessage } from './tracking.models';

export interface AmbulanceState {
  id: string;
  position: LatLng | null;
  /** en mètres par seconde */
  speed: number;
  heading: number;
  incidentId: string | null;
  dispatchId: string | null;
  targetType: TargetType | null;
  destination: LatLng | null;
  etaSeconds: number | null;
  /** temps déjà décompté de cette ETA avant la dernière donnée */
  etaElapsedMs: number;
  /** heure locale de la dernière donnée GPS nouvelle ; null si elle était déjà périmée au chargement */
  freshAt: number | null;
  trackingActive: boolean;
  arrived: boolean;
  /** heure (serveur) de la dernière position ou du dernier message */
  lastSeenAt: number | null;
  /** heure (serveur) du dernier message WebSocket appliqué */
  messageAt: number;
  /** heure locale du dernier message WebSocket appliqué */
  receivedAt: number;
}

/** En dessous, l'ambulance est considérée à l'arrêt (m/s) */
const MOVING_SPEED_MPS = 1;
/** Sans nouvelle donnée pendant ce délai, le compte à rebours se fige */
const STALE_AFTER_MS = 15_000;

export type Fleet = ReadonlyMap<string, AmbulanceState>;

/** Sur quoi porte l'abonnement : toute la flotte, une ambulance ou un incident */
export type Subscription = { kind: 'all' } | { kind: 'ambulance' | 'incident'; id: string };

/** Arrivée : signalée par le WebSocket, mémorisée par le service, ou ETA à zéro */
export function hasArrived(data: {
  arrived?: boolean | null;
  arrivalNotified?: boolean | null;
  estimatedEtaSeconds?: number | null;
}): boolean {
  return data.arrived === true || data.arrivalNotified === true || data.estimatedEtaSeconds === 0;
}

export function activityOf(state: AmbulanceState): AmbulanceActivity {
  if (state.arrived) {
    return 'ARRIVED';
  }
  return state.trackingActive ? 'MISSION' : 'IDLE';
}

/**
 * Les ids d'ambulance, d'incident et de patient partagent les mêmes noms de canal WebSocket
 * (ambulance « 1 » = incident « 1 ») : on revérifie donc chaque message.
 */
export function matches(subscription: Subscription, message: TrackingMessage): boolean {
  if (message.entityType !== 'AMBULANCE') {
    return false;
  }
  switch (subscription.kind) {
    case 'all':
      return true;
    case 'ambulance':
      return message.entityId === subscription.id;
    case 'incident':
      return message.incidentId === subscription.id;
  }
}

export function applyMessage(fleet: Fleet, message: TrackingMessage, now: number): Fleet {
  const current = fleet.get(message.entityId);
  const messageAt = Date.parse(message.occurredAt) || now;
  if (message.entityType !== 'AMBULANCE' || (current && messageAt < current.messageAt)) {
    return fleet;
  }

  // un champ absent (ancien service) garde la valeur connue ; null veut dire « aucune »
  const targetType = message.targetType !== undefined ? message.targetType : current?.targetType ?? null;
  const destination = message.destinationLatitude !== undefined
    ? toLatLng(message.destinationLatitude, message.destinationLongitude)
    : current?.destination ?? null;
  const trackingActive = message.targetType !== undefined
    ? message.targetType !== null
    : current?.trackingActive || message.incidentId !== null || message.dispatchId !== null;

  return withState(fleet, {
    id: message.entityId,
    position: toLatLng(message.latitude, message.longitude) ?? current?.position ?? null,
    speed: message.speed ?? current?.speed ?? 0,
    heading: message.heading ?? current?.heading ?? 0,
    incidentId: message.incidentId,
    dispatchId: message.dispatchId,
    targetType,
    destination,
    etaSeconds: message.estimatedEtaSeconds,
    ...countdown(current, message.estimatedEtaSeconds, targetType, destination, { freshAt: now }, now),
    trackingActive,
    arrived: hasArrived(message),
    lastSeenAt: messageAt,
    messageAt,
    receivedAt: now,
  });
}

/**
 * Réponse REST. Elle est ignorée si un message WebSocket est arrivé depuis l'envoi de la requête :
 * il est plus récent qu'elle.
 */
export function applyLocation(fleet: Fleet, dto: AmbulanceLocation, requestedAt: number, now: number): Fleet {
  const current = fleet.get(dto.ambulanceId);
  if (current && current.receivedAt > requestedAt) {
    return fleet;
  }
  const targetType = dto.targetType ?? null;
  const destination = toLatLng(dto.destinationLatitude, dto.destinationLongitude);
  const lastSeenAt = dto.lastUpdatedAt ? Date.parse(dto.lastUpdatedAt) : null;
  // une relecture de la même donnée ne la rajeunit pas ; au premier chargement, on se fie à son heure
  const recent = lastSeenAt !== null && now - lastSeenAt < STALE_AFTER_MS;
  let update: NewData = { freshAt: recent ? Math.min(now, lastSeenAt) : null };
  if (current) {
    update = lastSeenAt !== current.lastSeenAt ? { freshAt: now } : null;
  }

  return withState(fleet, {
    id: dto.ambulanceId,
    position: toLatLng(dto.latitude, dto.longitude),
    speed: dto.speed,
    heading: dto.heading,
    incidentId: dto.activeIncidentId,
    dispatchId: dto.activeDispatchId,
    targetType,
    destination,
    etaSeconds: dto.estimatedEtaSeconds,
    ...countdown(current, dto.estimatedEtaSeconds, targetType, destination, update, now),
    trackingActive: dto.trackingActive,
    arrived: hasArrived(dto),
    lastSeenAt,
    messageAt: current?.messageAt ?? 0,
    receivedAt: current?.receivedAt ?? 0,
  });
}

/**
 * Secondes restantes, null sans ETA. Le décompte local n'avance que si l'ambulance roule et que sa
 * dernière donnée est récente ; sinon la valeur reste figée.
 */
export function remainingSeconds(state: AmbulanceState, now: number): number | null {
  if (state.arrived) {
    return 0;
  }
  if (state.etaSeconds === null) {
    return null;
  }
  const elapsed = state.etaElapsedMs + tickedMs(state, now);
  return Math.max(0, state.etaSeconds - Math.floor(elapsed / 1000));
}

/** Ambulance visée par l'abonnement ; pour un incident, la plus récemment vue (réaffectation) */
export function selectAmbulance(fleet: Fleet, subscription: Subscription): AmbulanceState | null {
  switch (subscription.kind) {
    case 'all':
      return null;
    case 'ambulance':
      return fleet.get(subscription.id) ?? null;
    case 'incident':
      return [...fleet.values()]
        .filter((a) => a.incidentId === subscription.id)
        .sort((a, b) => (b.lastSeenAt ?? 0) - (a.lastSeenAt ?? 0))[0] ?? null;
  }
}

/**
 * Mission à montrer d'office : parmi les ambulances en mission dont une donnée récente est arrivée,
 * celle qui roule, puis la plus récemment vue (une nouvelle étape est encore à l'arrêt).
 */
export function recentlyMovingMission(fleet: Fleet): AmbulanceState | null {
  const moving = (a: AmbulanceState) => (a.speed >= MOVING_SPEED_MPS ? 1 : 0);
  return [...fleet.values()]
    .filter((a) => a.trackingActive && a.destination && a.freshAt !== null)
    .sort((a, b) => moving(b) - moving(a) || (b.lastSeenAt ?? 0) - (a.lastSeenAt ?? 0))[0] ?? null;
}

/** Temps à décompter depuis la dernière donnée */
function tickedMs(state: AmbulanceState, now: number): number {
  if (state.freshAt === null || state.speed < MOVING_SPEED_MPS) {
    return 0;
  }
  return Math.max(0, Math.min(now - state.freshAt, STALE_AFTER_MS));
}

/** null quand la réponse n'apporte aucune donnée nouvelle */
type NewData = Pick<AmbulanceState, 'freshAt'> | null;

/**
 * Le compte à rebours ne repart que si l'ETA, l'étape ou la destination changent.
 */
function countdown(
  current: AmbulanceState | undefined,
  eta: number | null,
  targetType: TargetType | null,
  destination: LatLng | null,
  update: NewData,
  now: number,
): Pick<AmbulanceState, 'etaElapsedMs' | 'freshAt'> {
  const unchanged = current
    && current.etaSeconds === eta
    && current.targetType === targetType
    && current.destination?.latitude === destination?.latitude
    && current.destination?.longitude === destination?.longitude;
  if (!unchanged) {
    return { etaElapsedMs: 0, freshAt: update ? update.freshAt : now };
  }
  return update
    ? { etaElapsedMs: current.etaElapsedMs + tickedMs(current, now), freshAt: update.freshAt }
    : { etaElapsedMs: current.etaElapsedMs, freshAt: current.freshAt };
}

function toLatLng(latitude: number | null | undefined, longitude: number | null | undefined): LatLng | null {
  return latitude === null || latitude === undefined || longitude === null || longitude === undefined
    ? null
    : { latitude, longitude };
}

function withState(fleet: Fleet, state: AmbulanceState): Fleet {
  return new Map(fleet).set(state.id, state);
}
