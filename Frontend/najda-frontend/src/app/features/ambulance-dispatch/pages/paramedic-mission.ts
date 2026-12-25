import { Component, computed, inject, signal } from '@angular/core';
import { DatePipe, DecimalPipe } from '@angular/common';
import { toObservable, toSignal } from '@angular/core/rxjs-interop';
import { FormBuilder, FormsModule, ReactiveFormsModule, Validators } from '@angular/forms';
import { DomSanitizer } from '@angular/platform-browser';
import { catchError, map, merge, of, Subject, switchMap, timer } from 'rxjs';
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
  protected readonly busy = signal(false);
  protected readonly selectedAmbulanceId = signal<number | null>(null);
  protected readonly paramedicUserId = signal('');

  protected readonly gpsForm = this.fb.nonNullable.group({
    latitude: [DEFAULT_TUNIS_POSITION.latitude, [Validators.required, Validators.min(-90), Validators.max(90)]],
    longitude: [DEFAULT_TUNIS_POSITION.longitude, [Validators.required, Validators.min(-180), Validators.max(180)]],
  });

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
      timer(0, 10_000).pipe(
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
              if (dispatch.ambulance?.latitude != null && dispatch.ambulance?.longitude != null) {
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
      next: () => {
        this.notify.success(`Statut mis à jour : ${DISPATCH_STATUS_LABELS[status]}`);
        this.busy.set(false);
        this.reload$.next();
      },
      error: (err) => {
        this.notify.error(err, 'Transition impossible');
        this.busy.set(false);
      },
    });
  }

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
