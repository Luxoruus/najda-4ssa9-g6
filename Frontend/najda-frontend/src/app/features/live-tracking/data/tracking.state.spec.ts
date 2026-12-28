import { AmbulanceLocation, TrackingMessage } from './tracking.models';
import {
  activityOf, AmbulanceState, applyLocation, applyMessage, Fleet, hasArrived, matches, recentlyMovingMission,
  remainingSeconds, selectAmbulance,
} from './tracking.state';

const T0 = Date.parse('2026-12-26T10:00:00Z');

const message = (over: Partial<TrackingMessage> = {}): TrackingMessage => ({
  messageType: 'LOCATION_UPDATE',
  entityType: 'AMBULANCE',
  entityId: '1',
  incidentId: '3',
  dispatchId: '7',
  latitude: 36.8,
  longitude: 10.18,
  speed: 15,
  heading: 90,
  estimatedEtaSeconds: 300,
  arrived: false,
  occurredAt: '2026-12-26T10:00:00Z',
  targetType: 'PATIENT',
  destinationLatitude: 36.81,
  destinationLongitude: 10.19,
  arrivalNotified: false,
  ...over,
});

const location = (over: Partial<AmbulanceLocation> = {}): AmbulanceLocation => ({
  ambulanceId: '1',
  latitude: 36.8,
  longitude: 10.18,
  speed: 0,
  heading: 0,
  destinationId: null,
  activeIncidentId: '3',
  activeDispatchId: null,
  estimatedEtaSeconds: 300,
  trackingActive: true,
  lastUpdatedAt: '2026-12-26T09:59:00Z',
  targetType: 'PATIENT',
  destinationLatitude: 36.81,
  destinationLongitude: 10.19,
  arrivalNotified: false,
  ...over,
});

const apply = (...messages: TrackingMessage[]): AmbulanceState =>
  messages.reduce<Fleet>((fleet, m, i) => applyMessage(fleet, m, T0 + i * 10_000), new Map()).get('1')!;

describe('tracking state', () => {
  it('keeps ambulance, incident and patient ids apart on shared channel names', () => {
    const otherAmbulanceOfIncident1 = message({ entityId: '9', incidentId: '1' });
    const patient1 = message({ entityType: 'PATIENT', incidentId: null });
    const ambulance = { kind: 'ambulance', id: '1' } as const;
    const incident = { kind: 'incident', id: '1' } as const;

    expect(matches(ambulance, message())).toBe(true);
    expect(matches(ambulance, otherAmbulanceOfIncident1)).toBe(false);
    expect(matches(ambulance, patient1)).toBe(false);
    expect(matches(incident, otherAmbulanceOfIncident1)).toBe(true);
    expect(matches(incident, message())).toBe(false);
    expect(matches({ kind: 'all' }, patient1)).toBe(false);
    expect(matches({ kind: 'all' }, message({ messageType: 'CONNECTED', entityType: 'SYSTEM' }))).toBe(false);
  });

  it('maps a mission message', () => {
    const state = apply(message());

    expect(state.position).toEqual({ latitude: 36.8, longitude: 10.18 });
    expect(state.destination).toEqual({ latitude: 36.81, longitude: 10.19 });
    expect(state.targetType).toBe('PATIENT');
    expect(activityOf(state)).toBe('MISSION');
  });

  it('ignores a message older than the one applied', () => {
    const state = apply(message(), message({ latitude: 36.0, occurredAt: '2026-12-26T09:00:00Z' }));

    expect(state.position!.latitude).toBe(36.8);
  });

  it('is idle without a mission', () => {
    const state = apply(message({
      targetType: null, incidentId: null, dispatchId: null, estimatedEtaSeconds: null,
      destinationLatitude: null, destinationLongitude: null,
    }));

    expect(activityOf(state)).toBe('IDLE');
    expect(state.destination).toBeNull();
    expect(remainingSeconds(state, T0)).toBeNull();
  });

  it('derives arrival from the WebSocket flag, the stored flag or a zero ETA', () => {
    expect(hasArrived({ arrived: true })).toBe(true);
    expect(hasArrived({ arrivalNotified: true })).toBe(true);
    expect(hasArrived({ estimatedEtaSeconds: 0 })).toBe(true);
    expect(hasArrived({ arrived: false, arrivalNotified: false, estimatedEtaSeconds: null })).toBe(false);
  });

  it('stays arrived on later pings and re-arms on the hospital leg', () => {
    const arrival = message({ messageType: 'ARRIVED', arrived: true, arrivalNotified: true, estimatedEtaSeconds: 0 });
    const ping = message({ arrivalNotified: true, estimatedEtaSeconds: 0, occurredAt: '2026-12-26T10:00:10Z' });
    expect(activityOf(apply(arrival, ping))).toBe('ARRIVED');

    const hospital = message({
      messageType: 'ETA_UPDATED', targetType: 'HOSPITAL', estimatedEtaSeconds: 600,
      destinationLatitude: 36.82, occurredAt: '2026-12-26T10:00:20Z',
    });
    const state = apply(arrival, ping, hospital);
    expect(activityOf(state)).toBe('MISSION');
    expect(state.targetType).toBe('HOSPITAL');
    expect(remainingSeconds(state, T0 + 20_000)).toBe(600);
  });

  it('drops the patient destination when the hospital has no coordinates', () => {
    const state = apply(message(), message({
      targetType: 'HOSPITAL', estimatedEtaSeconds: null,
      destinationLatitude: null, destinationLongitude: null,
    }));

    expect(state.destination).toBeNull();
    expect(state.arrived).toBe(false);
  });

  it('restarts the countdown only when the ETA or the leg changes', () => {
    const same = apply(message(), message());
    expect(same.etaElapsedMs).toBe(10_000);
    expect(remainingSeconds(same, T0 + 20_000)).toBe(280);

    const changed = apply(message(), message({ estimatedEtaSeconds: 200 }));
    expect(changed.etaElapsedMs).toBe(0);
    expect(remainingSeconds(changed, T0 + 10_000 + 500_000)).toBe(185);
  });

  it('counts down only while moving, and freezes on stale data', () => {
    const moving = apply(message());
    expect(remainingSeconds(moving, T0 + 8_000)).toBe(292);
    expect(remainingSeconds(moving, T0 + 600_000)).toBe(285);

    // à l'arrêt après 10 s de route : la valeur affichée est conservée, sans revenir à 300
    const stopped = apply(message(), message({ speed: 0 }));
    expect(remainingSeconds(stopped, T0 + 10_000)).toBe(290);
    expect(remainingSeconds(stopped, T0 + 600_000)).toBe(290);

    const restarted = apply(message(), message({ speed: 0 }), message());
    expect(remainingSeconds(restarted, T0 + 25_000)).toBe(285);
  });

  it('does not count a re-read or old REST position as fresh data', () => {
    const moving = location({ speed: 15, lastUpdatedAt: '2026-12-26T10:00:00Z' });
    const first = applyLocation(new Map(), moving, T0, T0);
    const reread = applyLocation(first, moving, T0 + 30_000, T0 + 30_000).get('1')!;
    expect(remainingSeconds(reread, T0 + 40_000)).toBe(285);

    const old = applyLocation(new Map(), moving, T0 + 600_000, T0 + 600_000).get('1')!;
    expect(remainingSeconds(old, T0 + 610_000)).toBe(300);
  });

  it('keeps known leg data when an older service omits the new fields', () => {
    const old = message({ occurredAt: '2026-12-26T10:00:10Z' });
    delete old.targetType;
    delete old.destinationLatitude;
    delete old.destinationLongitude;
    delete old.arrivalNotified;

    const state = apply(message(), old);
    expect(state.targetType).toBe('PATIENT');
    expect(state.destination).toEqual({ latitude: 36.81, longitude: 10.19 });
  });

  it('reads the REST location, including the arrival state', () => {
    const state = applyLocation(new Map(), location({ arrivalNotified: true }), T0, T0).get('1')!;

    expect(state.arrived).toBe(true);
    expect(state.destination).toEqual({ latitude: 36.81, longitude: 10.19 });
    expect(state.lastSeenAt).toBe(Date.parse('2026-12-26T09:59:00Z'));
  });

  it('prefers a WebSocket message received while the REST request was in flight', () => {
    const fleet = applyMessage(new Map(), message(), T0 + 100);

    expect(applyLocation(fleet, location({ latitude: 36.0 }), T0, T0 + 200)).toBe(fleet);
    expect(applyLocation(fleet, location({ latitude: 36.0 }), T0 + 150, T0 + 200).get('1')!.position!.latitude)
      .toBe(36.0);
  });

  it('clears a finished mission on resync', () => {
    const fleet = applyMessage(new Map(), message(), T0);
    const stopped = location({
      trackingActive: false, activeIncidentId: null, estimatedEtaSeconds: null, targetType: null,
      destinationLatitude: null, destinationLongitude: null,
    });

    const state = applyLocation(fleet, stopped, T0 + 1000, T0 + 1100).get('1')!;
    expect(activityOf(state)).toBe('IDLE');
    expect(state.destination).toBeNull();
  });

  it('follows the most recently seen ambulance of an incident', () => {
    let fleet = applyMessage(new Map(), message({ entityId: '1' }), T0);
    fleet = applyMessage(fleet, message({ entityId: '2', occurredAt: '2026-12-26T10:05:00Z' }), T0);

    expect(selectAmbulance(fleet, { kind: 'incident', id: '3' })!.id).toBe('2');
    expect(selectAmbulance(fleet, { kind: 'ambulance', id: '1' })!.id).toBe('1');
    expect(selectAmbulance(fleet, { kind: 'incident', id: '99' })).toBeNull();
  });
});

describe('recentlyMovingMission', () => {
  const fleetOf = (...messages: TrackingMessage[]): Fleet =>
    messages.reduce<Fleet>((fleet, m) => applyMessage(fleet, m, T0), new Map());

  it('prefers the moving ambulance, then the most recently seen one', () => {
    const later = '2026-12-26T10:00:05Z';
    const moving = message({ entityId: '1' });
    const newLeg = message({ entityId: '2', speed: 0, occurredAt: later });

    expect(recentlyMovingMission(fleetOf(moving, newLeg))!.id).toBe('1');
    expect(recentlyMovingMission(fleetOf({ ...moving, speed: 0 }, newLeg))!.id).toBe('2');
  });

  it('ignores ambulances without a mission or without recent data', () => {
    const idle = fleetOf(message({ targetType: null, destinationLatitude: null, destinationLongitude: null }));
    const old = applyLocation(new Map(), location(), T0, T0 + 3_600_000);

    expect(recentlyMovingMission(idle)).toBeNull();
    expect(recentlyMovingMission(old)).toBeNull();
  });
});
