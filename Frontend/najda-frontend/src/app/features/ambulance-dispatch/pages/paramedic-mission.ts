import { Component, computed, inject, signal } from '@angular/core';
import { DatePipe, DecimalPipe } from '@angular/common';
import { toObservable, toSignal } from '@angular/core/rxjs-interop';
import { FormBuilder, FormsModule, ReactiveFormsModule, Validators } from '@angular/forms';
import { DomSanitizer } from '@angular/platform-browser';
import { catchError, map, merge, of, Subject, switchMap, take, timer } from 'rxjs';
import { MatCardModule } from '@angular/material/card';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatSelectModule } from '@angular/material/select';

import { DispatchApi } from '../data/dispatch.api';
import {
  AMBULANCE_TYPE_LABELS,
  Ambulance,
  DISPATCH_LIFECYCLE,
  DISPATCH_STATUS_LABELS,
  DEFAULT_TUNIS_POSITION,
  Dispatch,
  DispatchStatus,
  NEXT_DISPATCH_ACTIONS,
  SEVERITY_LABELS,
} from '../data/dispatch.models';
import { DispatchStatusChip } from '../components/dispatch-status-chip';
import { NotificationService } from '../../../core/services/notification.service';

/** Rafraîchissement de la mission : l'arrivée détectée par le GPS apparaît sans recharger la page */
const MISSION_POLL_MS = 3_000;
/** Même valeur que tracking.simulator.start-delay-ms côté Live Tracking */
const SIMULATION_DELAY_S = 5;

type MissionResult =
  | { state: 'ok'; dispatch: Dispatch }
  | { state: 'none' }
  | { state: 'unreachable' };

/** Espace Ambulancier : mission en cours, progression du cycle de vie et GPS temps réel */
@Component({
  selector: 'app-paramedic-mission',
  imports: [
    DatePipe,
    DecimalPipe,
    FormsModule,
    ReactiveFormsModule,
    MatCardModule,
    MatButtonModule,
    MatIconModule,
    MatFormFieldModule,
    MatInputModule,
    MatSelectModule,
    DispatchStatusChip,
  ],
  templateUrl: './paramedic-mission.html',
  styleUrl: './paramedic-mission.scss',
})
export class ParamedicMission {
  private readonly api = inject(DispatchApi);
  private readonly notify = inject(NotificationService);
  private readonly sanitizer = inject(DomSanitizer);
  private readonly fb = inject(FormBuilder);

  protected readonly steps = DISPATCH_LIFECYCLE;
  protected readonly statusLabels = DISPATCH_STATUS_LABELS;
  protected readonly severityLabels = SEVERITY_LABELS;
  protected readonly typeLabels = AMBULANCE_TYPE_LABELS;

  private readonly reload$ = new Subject<void>();
  /** Ambulance dont le trajet simulé va démarrer ; null efface l'annonce */
  private readonly launch$ = new Subject<number | null>();
  protected readonly busy = signal(false);
  protected readonly selectedAmbulanceId = signal<number | null>(null);
  protected readonly paramedicUserId = signal('');

  protected readonly gpsForm = this.fb.nonNullable.group({
    latitude: [DEFAULT_TUNIS_POSITION.latitude, [Validators.required, Validators.min(-90), Validators.max(90)]],
    longitude: [DEFAULT_TUNIS_POSITION.longitude, [Validators.required, Validators.min(-180), Validators.max(180)]],
  });

  /** Secondes avant le départ du trajet simulé */
  protected readonly countdown = toSignal(
    this.launch$.pipe(
      switchMap((ambulanceId) =>
        ambulanceId === null
          ? of(null)
          : timer(0, 1000).pipe(
              take(SIMULATION_DELAY_S + 1),
              map((elapsed) =>
                elapsed < SIMULATION_DELAY_S ? { ambulanceId, seconds: SIMULATION_DELAY_S - elapsed } : null,
              ),
            ),
      ),
    ),
    { initialValue: null },
  );

  /** Liste des ambulances pour permettre de sélectionner son véhicule */
  protected readonly ambulances = toSignal(
    merge(timer(0, 15_000), this.reload$).pipe(
      switchMap(() => this.api.getAmbulances().pipe(catchError(() => of([] as Ambulance[])))),
      map((list) => {
        if (this.selectedAmbulanceId() === null && !this.paramedicUserId().trim() && list.length > 0) {
          const activeAmb = list.find((a) => a.status === 'BUSY') ?? list[0];
          this.selectedAmbulanceId.set(activeAmb.id);
        }
        return list;
      }),
    ),
    { initialValue: [] as Ambulance[] },
  );

  private readonly queryParams$ = toObservable(
    computed(() => ({
      ambulanceId: this.selectedAmbulanceId(),
      paramedicUserId: this.paramedicUserId().trim(),
    })),
  );

  private readonly missionResult = toSignal(
    merge(
      this.queryParams$,
      timer(0, MISSION_POLL_MS).pipe(
        map(() => ({
          ambulanceId: this.selectedAmbulanceId(),
          paramedicUserId: this.paramedicUserId().trim(),
        })),
      ),
      this.reload$.pipe(
        map(() => ({
          ambulanceId: this.selectedAmbulanceId(),
          paramedicUserId: this.paramedicUserId().trim(),
        })),
      ),
    ).pipe(
      switchMap(({ ambulanceId, paramedicUserId }) => {
        if (ambulanceId === null && !paramedicUserId) {
          return of<MissionResult>({ state: 'none' });
        }
        return this.api
          .getCurrentForParamedic(paramedicUserId ? null : ambulanceId, paramedicUserId || null)
          .pipe(
            map((dispatch): MissionResult => {
              // ne pas écraser une position en cours de saisie
              if (
                !this.gpsForm.dirty &&
                dispatch.ambulance?.latitude != null &&
                dispatch.ambulance?.longitude != null
              ) {
                this.gpsForm.patchValue(
                  { latitude: dispatch.ambulance.latitude, longitude: dispatch.ambulance.longitude },
                  { emitEvent: false },
                );
              }
              return { state: 'ok', dispatch };
            }),
            catchError((err) =>
              of<MissionResult>({ state: err?.status === 404 ? 'none' : 'unreachable' }),
            ),
          );
      }),
    ),
    { initialValue: { state: 'none' } as MissionResult },
  );

  protected readonly mission = computed(() => {
    const r = this.missionResult();
    return r.state === 'ok' ? r.dispatch : null;
  });

  protected readonly unreachable = computed(() => this.missionResult().state === 'unreachable');

  /** Transport lancé sans coordonnées d'hôpital : aucun trajet ne peut être simulé */
  protected readonly missingHospitalPosition = computed(() => {
    const m = this.mission();
    return m?.status === 'TRANSPORTING' && !hasHospitalPosition(m);
  });

  protected readonly nextActions = computed(() => {
    const m = this.mission();
    return m ? NEXT_DISPATCH_ACTIONS[m.status] : [];
  });

  protected readonly currentStep = computed(() => {
    const m = this.mission();
    if (!m || m.status === 'CANCELLED') return -1;
    return DISPATCH_LIFECYCLE.indexOf(m.status);
  });

  /** Carte OpenStreetMap centrée sur la destination courante (patient ou hôpital) */
  private readonly mapUrl = computed(() => {
    const m = this.mission();
    if (!m) return null;
    const toHospital = m.status === 'TRANSPORTING' || m.status === 'AT_HOSPITAL';
    const lat = toHospital && m.hospital?.latitude != null ? m.hospital.latitude : m.pickupLat;
    const lng = toHospital && m.hospital?.longitude != null ? m.hospital.longitude : m.pickupLng;
    const d = 0.012;
    const bbox = [lng - d, lat - d, lng + d, lat + d].map((v) => v.toFixed(5)).join(',');
    return `https://www.openstreetmap.org/export/embed.html?bbox=${bbox}&layer=mapnik&marker=${lat},${lng}`;
  });

  protected readonly safeMapUrl = computed(() => {
    const url = this.mapUrl();
    return url ? this.sanitizer.bypassSecurityTrustResourceUrl(url) : null;
  });

  protected selectAmbulance(id: number): void {
    this.paramedicUserId.set('');
    this.selectedAmbulanceId.set(id);
    this.gpsForm.markAsPristine();
    this.launch$.next(null);
  }

  protected searchByParamedic(): void {
    this.reload$.next();
  }

  protected refresh(): void {
    this.reload$.next();
  }

  protected stepState(index: number): 'done' | 'current' | 'todo' {
    const current = this.currentStep();
    if (current < 0 || index > current) return 'todo';
    return index === current ? 'current' : 'done';
  }

  protected advanceStatus(status: DispatchStatus): void {
    const m = this.mission();
    if (!m) return;
    this.busy.set(true);
    this.api.updateDispatchStatus(m.id, status).subscribe({
      next: (updated) => {
        this.announce(status, updated);
        this.busy.set(false);
        this.reload$.next();
      },
      error: (err) => {
        this.notify.error(err, 'Transition impossible');
        this.busy.set(false);
      },
    });
  }

  /** « Partir en route » et « Démarrer transport hôpital » lancent chacun un trajet simulé */
  private announce(status: DispatchStatus, m: Dispatch): void {
    const ambulanceId = m.ambulance?.id;
    const startsLeg = status === 'EN_ROUTE' || status === 'TRANSPORTING';
    if (status === 'TRANSPORTING' && !hasHospitalPosition(m)) {
      this.launch$.next(null);
      this.notify.success('Coordonnées de l\'hôpital manquantes : aucun trajet ne sera simulé');
    } else if (startsLeg && ambulanceId !== undefined) {
      this.launch$.next(ambulanceId);
      this.notify.success(simulationMessage(SIMULATION_DELAY_S, ambulanceId));
    } else {
      this.launch$.next(null);
      this.notify.success(`Statut mis à jour : ${DISPATCH_STATUS_LABELS[status]}`);
    }
  }

  protected readonly simulationMessage = simulationMessage;

  protected updateGps(): void {
    const m = this.mission();
    if (!m?.ambulance || this.gpsForm.invalid) {
      this.gpsForm.markAllAsTouched();
      return;
    }
    const { latitude, longitude } = this.gpsForm.getRawValue();
    this.busy.set(true);
    this.api.updateLiveTrackingLocation(m.ambulance.id, { latitude, longitude }).subscribe({
      next: () => {
        this.gpsForm.markAsPristine();
        this.notify.success('Position GPS envoyée à Live Tracking et ETA recalculé');
        this.busy.set(false);
        this.reload$.next();
      },
      error: (err) => {
        this.notify.error(err, 'Impossible de mettre à jour la position');
        this.busy.set(false);
      },
    });
  }
}

function hasHospitalPosition(m: Dispatch): boolean {
  return m.hospital?.latitude != null && m.hospital.longitude != null;
}

function simulationMessage(seconds: number, ambulanceId: number): string {
  return `Trajet simulé dans ${seconds} s — basculez sur l'onglet Suivi (ambulance #${ambulanceId})`;
}
