import { Component, DestroyRef, effect, inject, input, model, output, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { catchError, finalize, map, Observable, of, switchMap, tap } from 'rxjs';
import { MatButtonModule } from '@angular/material/button';
import { MatButtonToggleModule } from '@angular/material/button-toggle';
import { MatExpansionModule } from '@angular/material/expansion';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatSelectModule } from '@angular/material/select';

import { Badge } from '../../../shared/ui/badge';
import { NotificationService } from '../../../core/services/notification.service';
import { ActiveSimulations, SimulationPlan } from '../data/active-simulations';
import { formatDistance, formatDuration, haversineMeters } from '../data/geo';
import { TrackingApi } from '../data/tracking.api';
import {
  AmbulanceLocation, ARRIVAL_RADIUS_M, HOSPITAL_PLACES, LatLng, LEG_LABELS, PATIENT_PLACES, Place, RouteResponse,
  TargetType,
} from '../data/tracking.models';
import { Fleet } from '../data/tracking.state';

export type PlaceTarget = 'origin' | 'destination' | 'gps';

/** Réponse à une position envoyée à la main, avec l'heure d'envoi de la requête */
export interface ManualFix {
  location: AmbulanceLocation;
  requestedAt: number;
}

/** Démonstration : calcul d'itinéraire, ambulance simulée et position GPS envoyée à la main */
@Component({
  selector: 'app-simulator-panel',
  imports: [
    ReactiveFormsModule, MatButtonModule, MatButtonToggleModule, MatExpansionModule, MatFormFieldModule,
    MatIconModule, MatInputModule, MatSelectModule, Badge,
  ],
  template: `
    <mat-expansion-panel [expanded]="expanded()" (opened)="expanded.set(true)" (closed)="expanded.set(false)">
      <mat-expansion-panel-header>
        <mat-panel-title>Démonstration : itinéraire et simulateur</mat-panel-title>
      </mat-expansion-panel-header>

      <form [formGroup]="form" (ngSubmit)="start()">
        <div class="pair">
          <mat-form-field appearance="outline" subscriptSizing="dynamic">
            <mat-label>Ambulance n°</mat-label>
            <input matInput formControlName="ambulanceId">
          </mat-form-field>
          <mat-form-field appearance="outline" subscriptSizing="dynamic">
            <mat-label>Incident n° (option)</mat-label>
            <input matInput formControlName="incidentId">
          </mat-form-field>
        </div>

        <mat-button-toggle-group formControlName="targetType" aria-label="Étape de la mission"
                                 (change)="onLegChange($event.value)">
          <mat-button-toggle value="PATIENT">{{ legLabels.PATIENT }}</mat-button-toggle>
          <mat-button-toggle value="HOSPITAL">{{ legLabels.HOSPITAL }}</mat-button-toggle>
        </mat-button-toggle-group>

        <div class="place">
          <mat-form-field appearance="outline" subscriptSizing="dynamic">
            <mat-label>Départ (A)</mat-label>
            <mat-select [value]="origin().key" (selectionChange)="choose('origin', $event.value)">
              @for (p of allPlaces; track p.key) {
                <mat-option [value]="p.key">{{ p.label }}</mat-option>
              }
              @if (origin().key === 'custom') {
                <mat-option value="custom">{{ origin().label }}</mat-option>
              }
            </mat-select>
          </mat-form-field>
          <button mat-icon-button type="button" (click)="pick.emit('origin')"
                  [class.picking]="picking() === 'origin'" aria-label="Choisir le départ sur la carte">
            <mat-icon>add_location_alt</mat-icon>
          </button>
        </div>

        <div class="place">
          <mat-form-field appearance="outline" subscriptSizing="dynamic">
            <mat-label>Arrivée (B)</mat-label>
            <mat-select [value]="destination().key" (selectionChange)="choose('destination', $event.value)">
              @for (p of destinations(); track p.key) {
                <mat-option [value]="p.key">{{ p.label }}</mat-option>
              }
              @if (destination().key === 'custom') {
                <mat-option value="custom">{{ destination().label }}</mat-option>
              }
            </mat-select>
          </mat-form-field>
          <button mat-icon-button type="button" (click)="pick.emit('destination')"
                  [class.picking]="picking() === 'destination'" aria-label="Choisir l'arrivée sur la carte">
            <mat-icon>add_location_alt</mat-icon>
          </button>
        </div>

        <div class="pair">
          <mat-form-field appearance="outline" subscriptSizing="dynamic">
            <mat-label>Vitesse (km/h)</mat-label>
            <input matInput type="number" min="5" max="150" formControlName="speedKmh">
          </mat-form-field>
          <mat-form-field appearance="outline" subscriptSizing="dynamic">
            <mat-label>Pas (ms)</mat-label>
            <input matInput type="number" min="200" max="10000" step="100" formControlName="stepIntervalMs">
          </mat-form-field>
        </div>

        @if (activeDispatch(); as dispatch) {
          <p class="warning">
            Cette ambulance suit la mission #{{ dispatch }} : la simulation publie de vrais événements
            (arrivée, ETA) vers les autres services.
          </p>
        }

        @if (route(); as r) {
          <p class="route">
            {{ formatDistance(r.distanceInMeters) }} · {{ formatDuration(r.estimatedTimeInSeconds) }}
            <app-badge [tone]="r.provider === 'OSRM' ? 'transmitted' : 'pending'">
              {{ r.provider === 'OSRM' ? 'OSRM' : 'Estimation à vol d\\'oiseau' }}
            </app-badge>
          </p>
        }

        <div class="btn-row">
          <button mat-stroked-button type="button" [disabled]="busy()" (click)="calculate()">
            <mat-icon>route</mat-icon> Calculer l'itinéraire
          </button>
          <button mat-flat-button type="submit" [disabled]="busy() || form.invalid">
            <mat-icon>play_arrow</mat-icon> Démarrer
          </button>
          <button mat-stroked-button type="button" [disabled]="busy()" (click)="stop()">
            <mat-icon>stop</mat-icon> Arrêter
          </button>
        </div>
      </form>

      <form class="manual" [formGroup]="gpsForm" (ngSubmit)="ping()">
        <h3>Position GPS manuelle (G)</h3>
        <div class="pair">
          <mat-form-field appearance="outline" subscriptSizing="dynamic">
            <mat-label>Latitude</mat-label>
            <input matInput type="number" step="any" formControlName="latitude">
          </mat-form-field>
          <mat-form-field appearance="outline" subscriptSizing="dynamic">
            <mat-label>Longitude</mat-label>
            <input matInput type="number" step="any" formControlName="longitude">
          </mat-form-field>
        </div>

        @if (wouldArrive()) {
          <p class="warning">Ce point est à moins de 50 m de la destination : l'envoi déclarera l'arrivée.</p>
        }
        @if (alreadyArrived()) {
          <p class="warning">
            Cette ambulance est déjà marquée arrivée et le restera jusqu'à une nouvelle mission (Démarrer).
          </p>
        }

        <button mat-stroked-button type="button" [class.picking]="picking() === 'gps'" (click)="pick.emit('gps')">
          <mat-icon>add_location_alt</mat-icon> Choisir sur la carte
        </button>
        <button mat-flat-button type="submit" [disabled]="busy() || form.invalid || gpsForm.invalid">
          <mat-icon>satellite_alt</mat-icon> Envoyer la position GPS
        </button>
      </form>
    </mat-expansion-panel>
  `,
  styles: `
    :host { display: block; }
    form { display: flex; flex-direction: column; gap: 12px; }
    .pair { display: flex; gap: 10px; }
    .pair mat-form-field { flex: 1 1 0; min-width: 0; }
    .place { display: flex; align-items: center; gap: 4px; }
    .place mat-form-field { flex: 1; min-width: 0; }
    .picking { background: var(--najda-coral-soft); color: var(--najda-coral-deep); }
    .manual { margin-top: 16px; padding-top: 12px; border-top: 1px solid var(--najda-divider); }
    h3 { margin: 0; font-size: 13px; font-weight: 600; }
    .route { display: flex; align-items: center; gap: 8px; margin: 0; font-weight: 600; }
    .warning {
      margin: 0; padding: 10px 12px; border-radius: var(--radius-sm); font-size: 12px;
      background: var(--st-pending-bg); color: var(--st-pending);
    }
  `,
})
export class SimulatorPanel {
  private readonly api = inject(TrackingApi);
  private readonly simulations = inject(ActiveSimulations);
  private readonly notify = inject(NotificationService);
  private readonly destroyRef = inject(DestroyRef);
  private readonly fb = inject(FormBuilder);

  readonly origin = model.required<Place>();
  readonly destination = model.required<Place>();
  readonly expanded = model(false);
  readonly picking = input<PlaceTarget | null>(null);
  readonly fleet = input<Fleet>(new Map());
  readonly gps = model.required<LatLng>();

  readonly pick = output<PlaceTarget>();
  /** Itinéraire calculé, à dessiner sur la carte */
  readonly preview = output<LatLng[]>();
  readonly started = output<string>();
  readonly located = output<ManualFix>();

  protected readonly legLabels = LEG_LABELS;
  protected readonly formatDistance = formatDistance;
  protected readonly formatDuration = formatDuration;
  protected readonly allPlaces = [...PATIENT_PLACES, ...HOSPITAL_PLACES];
  protected readonly busy = signal(false);
  protected readonly route = signal<RouteResponse | null>(null);

  protected readonly form = this.fb.nonNullable.group({
    ambulanceId: ['1', [Validators.required, Validators.pattern(/^[\w-]+$/)]],
    incidentId: ['', Validators.pattern(/^[\w-]*$/)],
    targetType: ['PATIENT' as TargetType],
    speedKmh: [50, [Validators.required, Validators.min(5), Validators.max(150)]],
    stepIntervalMs: [1000, [Validators.required, Validators.min(200), Validators.max(10000)]],
  });

  protected readonly gpsForm = this.fb.nonNullable.group({
    latitude: [0, [Validators.required, Validators.min(-90), Validators.max(90)]],
    longitude: [0, [Validators.required, Validators.min(-180), Validators.max(180)]],
  });

  constructor() {
    effect(() => {
      const { latitude, longitude } = this.gps();
      const current = this.gpsForm.getRawValue();
      // ne pas réécrire un champ en cours de saisie
      if (current.latitude !== latitude || current.longitude !== longitude) {
        this.gpsForm.setValue({ latitude, longitude }, { emitEvent: false });
      }
    });
    this.gpsForm.valueChanges.pipe(takeUntilDestroyed()).subscribe(() => {
      if (this.gpsForm.valid) {
        this.gps.set(this.gpsForm.getRawValue());
      }
    });
  }

  protected wouldArrive(): boolean {
    const destination = this.ambulance()?.destination;
    return !!destination && haversineMeters(this.gps(), destination) <= ARRIVAL_RADIUS_M;
  }

  protected alreadyArrived(): boolean {
    return this.ambulance()?.arrived ?? false;
  }

  private ambulance() {
    return this.fleet().get(this.form.controls.ambulanceId.value.trim());
  }

  protected destinations(): Place[] {
    return this.placesFor(this.form.controls.targetType.value);
  }

  protected activeDispatch(): string | null {
    return this.ambulance()?.dispatchId ?? null;
  }

  protected choose(target: PlaceTarget, key: string): void {
    const place = this.allPlaces.find((p) => p.key === key);
    if (place) {
      this[target].set(place);
      this.clearRoute();
    }
  }

  /** Comme dans la réalité : le transport vers l'hôpital part de chez le patient */
  protected onLegChange(leg: TargetType): void {
    const places = this.placesFor(leg);
    const destination = this.destination();
    if (destination.key !== 'custom' && !places.some((p) => p.key === destination.key)) {
      this.origin.set(destination);
      this.destination.set(places[0]);
      this.clearRoute();
    }
  }

  protected calculate(): void {
    const { ambulanceId, incidentId } = this.form.getRawValue();
    this.run(this.api.calculateRoute({
      ambulanceId: ambulanceId.trim() || null,
      incidentId: incidentId.trim() || null,
      origin: this.coordinates(this.origin()),
      destination: this.coordinates(this.destination()),
    }), 'Calcul d\'itinéraire impossible', (route) => {
      this.route.set(route);
      this.preview.emit(route.pathPoints);
    });
  }

  protected start(): void {
    if (this.form.invalid || this.busy()) {
      return;
    }
    const v = this.form.getRawValue();
    const ambulanceId = v.ambulanceId.trim();
    const plan: SimulationPlan = {
      ambulanceId,
      incidentId: v.incidentId.trim() || null,
      destination: this.coordinates(this.destination()),
      stepIntervalMs: v.stepIntervalMs,
      speedMps: v.speedKmh / 3.6,
      targetType: v.targetType,
    };
    this.run(this.api.startSimulation({ ...plan, origin: this.coordinates(this.origin()) }),
      'Impossible de démarrer la simulation', () => {
      this.simulations.set(plan);
      this.clearRoute();
      this.notify.success(`Simulation démarrée : ambulance #${ambulanceId}`);
      this.started.emit(ambulanceId);
    });
  }

  protected stop(): void {
    const ambulanceId = this.form.controls.ambulanceId.value.trim();
    if (!ambulanceId) {
      return;
    }
    this.run(this.api.stopSimulation(ambulanceId), 'Impossible d\'arrêter la simulation', ({ stopped }) => {
      this.simulations.delete(ambulanceId);
      this.notify.success(stopped ? 'Simulation arrêtée' : 'Aucune simulation en cours pour cette ambulance');
    });
  }

  /**
   * La position manuelle remplace la simulation : sinon le pas suivant l'écraserait aussitôt.
   * Une simulation en cours reprend ensuite depuis G (détour) ; sinon l'ambulance reste à l'arrêt en G.
   */
  protected ping(): void {
    if (this.form.invalid || this.gpsForm.invalid || this.busy()) {
      return;
    }
    const ambulanceId = this.form.controls.ambulanceId.value.trim();
    const point = this.gpsForm.getRawValue();
    this.run(this.api.stopSimulation(ambulanceId).pipe(switchMap(({ stopped }) => {
      const plan = stopped ? this.simulations.get(ambulanceId) : undefined;
      this.simulations.delete(ambulanceId);
      const requestedAt = Date.now();
      const update = { ...point, speed: plan?.speedMps ?? 0, heading: 0 };
      return this.api.updateLocation(ambulanceId, update).pipe(
        tap((location) => this.located.emit({ location, requestedAt })),
        switchMap((location) => {
          const arrived = location.arrivalNotified === true || location.estimatedEtaSeconds === 0;
          if (plan && !arrived && (location.estimatedEtaSeconds ?? 0) > 0) {
            return this.resume(plan, point);
          }
          if (!plan) {
            this.startFrom(ambulanceId, point);
          }
          this.notify.success(stopped
            ? `Position GPS envoyée, simulation arrêtée : ambulance #${ambulanceId}`
            : `Position GPS envoyée : ambulance #${ambulanceId}`);
          return of(null);
        }),
      );
    })), 'Envoi de la position impossible', () => {});
  }

  private resume(plan: SimulationPlan, origin: LatLng): Observable<unknown> {
    return this.api.startSimulation({ ...plan, origin }).pipe(
      tap(() => {
        this.simulations.set(plan);
        this.notify.success(`Détour : l'ambulance #${plan.ambulanceId} reprend sa route depuis G`);
        this.started.emit(plan.ambulanceId);
      }),
      map(() => null),
      catchError((err) => {
        this.notify.error(err, 'Position envoyée, mais la simulation n\'a pas pu reprendre');
        return of(null);
      }),
    );
  }

  /** Le prochain « Démarrer » repart de G au lieu de ramener l'ambulance à l'ancien départ */
  private startFrom(ambulanceId: string, { latitude, longitude }: LatLng): void {
    if (this.form.controls.ambulanceId.value.trim() !== ambulanceId) {
      return;
    }
    const label = `Position GPS (${latitude.toFixed(4)}, ${longitude.toFixed(4)})`;
    this.origin.set({ key: 'custom', label, latitude, longitude });
    this.clearRoute();
  }

  private run<T>(request: Observable<T>, failure: string, success: (value: T) => void): void {
    this.busy.set(true);
    request.pipe(finalize(() => this.busy.set(false)), takeUntilDestroyed(this.destroyRef)).subscribe({
      next: success,
      error: (err) => this.notify.error(err, failure),
    });
  }

  private clearRoute(): void {
    this.route.set(null);
    this.preview.emit([]);
  }

  private placesFor(leg: TargetType): Place[] {
    return leg === 'HOSPITAL' ? HOSPITAL_PLACES : PATIENT_PLACES;
  }

  private coordinates({ latitude, longitude }: Place): LatLng {
    return { latitude, longitude };
  }
}
