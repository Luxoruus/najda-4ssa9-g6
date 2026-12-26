import { Component, computed, input } from '@angular/core';
import { DatePipe } from '@angular/common';
import { MatIconModule } from '@angular/material/icon';

import { Badge, BadgeTone } from '../../../shared/ui/badge';
import { formatDistance, formatDuration, haversineMeters, remainingAlongPath, toKmh } from '../data/geo';
import { ACTIVITY_LABELS, AmbulanceActivity, LatLng, LEG_LABELS } from '../data/tracking.models';
import { activityOf, AmbulanceState, remainingSeconds } from '../data/tracking.state';

const ACTIVITY_TONES: Record<AmbulanceActivity, BadgeTone> = {
  MISSION: 'coral',
  ARRIVED: 'normal',
  IDLE: 'neutral',
};

/** Télémétrie d'une ambulance : étape, temps et distance restants, vitesse, arrivée */
@Component({
  selector: 'app-telemetry-card',
  imports: [DatePipe, MatIconModule, Badge],
  template: `
    <article class="n-card" [class.large]="large()">
      <div class="n-card-head">
        <div>
          <h2 class="n-card-title">Ambulance #{{ ambulance().id }}</h2>
          <p class="n-card-sub">
            @if (ambulance().incidentId; as incident) { Incident #{{ incident }} }
            @if (ambulance().dispatchId; as dispatch) { · Mission #{{ dispatch }} }
            @if (!ambulance().incidentId && !ambulance().dispatchId) { Sans mission rattachée }
          </p>
        </div>
        <app-badge [tone]="activityTone()" [dot]="true">{{ activityLabel() }}</app-badge>
      </div>

      @if (ambulance().arrived) {
        <div class="arrival" role="alert">
          <mat-icon>check_circle</mat-icon>
          <span>{{ arrivalText() }}</span>
        </div>
      } @else {
        <div class="eta">
          <span class="caption">
            {{ legLabel() }}
          </span>
          <strong>{{ etaText() }}</strong>
        </div>
      }

      <dl>
        <div>
          <dt>Distance restante</dt>
          <dd>
            {{ distanceText() }}
            @if (distance()?.straight) { <span class="hint">à vol d'oiseau</span> }
          </dd>
        </div>
        <div>
          <dt>Vitesse</dt>
          <dd>{{ speedKmh() }} km/h</dd>
        </div>
        <div>
          <dt>Dernière donnée</dt>
          <dd>
            @if (ambulance().lastSeenAt; as seen) { {{ seen | date: 'HH:mm:ss' }} } @else { — }
          </dd>
        </div>
      </dl>
      <ng-content />
    </article>
  `,
  styles: `
    :host { display: block; }
    .eta { display: flex; flex-direction: column; margin-bottom: 14px; }
    .caption { font-size: 12px; font-weight: 500; color: var(--najda-muted); }
    .eta strong { font-size: 30px; font-weight: 700; letter-spacing: -0.5px; line-height: 1.2; }
    .large .eta strong { font-size: 48px; }
    .arrival {
      display: flex; align-items: center; gap: 10px; margin-bottom: 14px; padding: 12px 14px;
      border-radius: var(--radius-sm); background: var(--st-normal-bg); color: var(--st-normal); font-weight: 600;
    }
    dl { display: flex; flex-wrap: wrap; gap: 14px 24px; margin: 0; }
    dt { font-size: 11px; color: var(--najda-muted); }
    dd { margin: 0; font-size: 15px; font-weight: 600; }
    .hint { display: block; font-size: 11px; font-weight: 400; color: var(--najda-muted); }
  `,
})
export class TelemetryCard {
  readonly ambulance = input.required<AmbulanceState>();
  /** Itinéraire affiché, pour la distance restante le long de la route */
  readonly path = input<LatLng[]>([]);
  readonly now = input.required<number>();
  readonly large = input(false);

  private readonly activity = computed(() => activityOf(this.ambulance()));
  protected readonly activityLabel = computed(() => ACTIVITY_LABELS[this.activity()]);
  protected readonly activityTone = computed(() => ACTIVITY_TONES[this.activity()]);
  protected readonly speedKmh = computed(() => toKmh(this.ambulance().speed));

  protected readonly legLabel = computed(() => {
    const leg = this.ambulance().targetType;
    if (leg) {
      return LEG_LABELS[leg];
    }
    return this.ambulance().trackingActive ? 'Destination' : 'Aucune mission en cours';
  });

  protected readonly arrivalText = computed(() => {
    switch (this.ambulance().targetType) {
      case 'PATIENT': return 'Arrivée auprès du patient';
      case 'HOSPITAL': return 'Arrivée à l\'hôpital';
      default: return 'Arrivée à destination';
    }
  });

  protected readonly etaText = computed(() => {
    const seconds = remainingSeconds(this.ambulance(), this.now());
    if (seconds === null) {
      return '—';
    }
    return seconds === 0 ? 'Arrivée imminente' : formatDuration(seconds);
  });

  protected readonly distance = computed(() => {
    const { position, destination, arrived } = this.ambulance();
    if (!position || !destination || arrived) {
      return null;
    }
    const alongRoute = remainingAlongPath(this.path(), position);
    return alongRoute === null
      ? { meters: haversineMeters(position, destination), straight: true }
      : { meters: alongRoute, straight: false };
  });

  protected readonly distanceText = computed(() => {
    const distance = this.distance();
    if (distance) {
      return formatDistance(distance.meters);
    }
    return this.ambulance().arrived ? '0 m' : '—';
  });
}
