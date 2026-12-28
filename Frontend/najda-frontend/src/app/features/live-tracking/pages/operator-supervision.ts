import { Component, computed, effect, inject, signal, untracked } from '@angular/core';
import { RouterLink } from '@angular/router';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';

import { PageHeader } from '../../../shared/ui/page-header';
import { StatePanel } from '../../../shared/ui/state-panel';
import { ConnectionBadge } from '../components/connection-badge';
import { NearestPanel } from '../components/nearest-panel';
import { ManualFix, PlaceTarget, SimulatorPanel } from '../components/simulator-panel';
import { TelemetryCard } from '../components/telemetry-card';
import { injectRoutePath } from '../data/route-path';
import { LatLng, MANUAL_GPS_DEFAULT, PATIENT_PLACES, Place, TUNIS_CENTER } from '../data/tracking.models';
import { activityOf, recentlyMovingMission } from '../data/tracking.state';
import { TrackingStore } from '../data/tracking.store';
import { MapCircle, MapDestination, MapPoint, TrackingMap } from '../map/tracking-map';

/** Opérateur : toutes les ambulances en direct, recherche par proximité et démonstration */
@Component({
  selector: 'app-operator-supervision',
  imports: [
    RouterLink, MatButtonModule, MatIconModule, PageHeader, StatePanel, ConnectionBadge, NearestPanel,
    SimulatorPanel, TelemetryCard, TrackingMap,
  ],
  providers: [TrackingStore],
  templateUrl: './operator-supervision.html',
  styleUrl: './operator-supervision.scss',
})
export class OperatorSupervision {
  protected readonly store = inject(TrackingStore);

  protected readonly selectedId = signal<string | null>(null);
  /** « Fermer » a été cliqué : plus de sélection automatique */
  private dismissed = false;
  /** Ce que le prochain clic sur la carte doit remplir */
  protected readonly picking = signal<'center' | PlaceTarget | null>(null);
  /** Champ du simulateur en attente d'un clic sur la carte */
  protected readonly placeTarget = computed<PlaceTarget | null>(() => {
    const target = this.picking();
    return target === 'center' ? null : target;
  });
  protected readonly center = signal<LatLng>(TUNIS_CENTER);
  protected readonly radius = signal(5000);
  /** La zone de recherche est dessinée dès qu'un centre, un rayon ou une recherche est choisi */
  protected readonly areaShown = signal(false);
  protected readonly circle = computed<MapCircle | null>(() =>
    this.areaShown() ? { center: this.center(), meters: this.radius() } : null);
  /** Position saisie pour l'envoi GPS manuel, volontairement à l'écart des itinéraires de démonstration */
  protected readonly gps = signal<LatLng>(MANUAL_GPS_DEFAULT);
  /** Dernière position envoyée à la main, sur laquelle la carte se centre */
  protected readonly focusPoint = signal<LatLng | null>(null);
  protected readonly origin = signal<Place>(PATIENT_PLACES.find((p) => p.key === 'bab-saadoun')!);
  protected readonly destination = signal<Place>(PATIENT_PLACES[0]);
  protected readonly simulatorOpen = signal(false);
  protected readonly draftRoute = signal<LatLng[]>([]);

  protected readonly ambulances = computed(() => [...this.store.fleet().values()]);
  protected readonly counts = computed(() => {
    const counts = { MISSION: 0, ARRIVED: 0, IDLE: 0 };
    this.ambulances().forEach((a) => counts[activityOf(a)]++);
    return counts;
  });

  protected readonly selected = computed(() => {
    const id = this.selectedId();
    return id ? this.store.fleet().get(id) ?? null : null;
  });
  protected readonly routePath = injectRoutePath(this.selected);

  protected readonly mapDestination = computed<MapDestination | null>(() => {
    const a = this.selected();
    return a?.destination ? { position: a.destination, targetType: a.targetType } : null;
  });

  protected readonly points = computed<MapPoint[]>(() => {
    const points: MapPoint[] = [];
    if (this.simulatorOpen()) {
      points.push(
        { label: 'A', position: this.origin() },
        { label: 'B', position: this.destination() },
        { label: 'G', position: this.gps() },
      );
    }
    if (this.areaShown() || this.picking() === 'center') {
      points.push({ label: '◎', position: this.center() });
    }
    return points;
  });

  constructor() {
    this.store.connect({ kind: 'all' });
    effect(() => {
      const mission = recentlyMovingMission(this.store.fleet());
      if (mission && !this.dismissed && untracked(this.selectedId) === null) {
        this.selectedId.set(mission.id);
      }
    });
  }

  protected closeSelection(): void {
    this.dismissed = true;
    this.selectedId.set(null);
  }

  protected onMapClick(position: LatLng): void {
    const target = this.picking();
    if (!target) {
      return;
    }
    if (target === 'center') {
      this.center.set(position);
      this.areaShown.set(true);
    } else if (target === 'gps') {
      this.gps.set(position);
    } else {
      const label = `Point sur la carte (${position.latitude.toFixed(4)}, ${position.longitude.toFixed(4)})`;
      this[target].set({ key: 'custom', label, ...position });
      this.draftRoute.set([]);
    }
    this.picking.set(null);
  }

  protected onStarted(ambulanceId: string): void {
    this.selectedId.set(ambulanceId);
    this.store.resync();
  }

  protected onRadius(meters: number): void {
    this.radius.set(meters);
    this.areaShown.set(true);
  }

  protected onLocated({ location, requestedAt }: ManualFix): void {
    this.store.apply(location, requestedAt);
    this.selectedId.set(location.ambulanceId);
    if (location.latitude !== null && location.longitude !== null) {
      this.focusPoint.set({ latitude: location.latitude, longitude: location.longitude });
    }
  }
}
