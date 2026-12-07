import { Component, computed, inject, signal } from '@angular/core';
import { DatePipe, DecimalPipe } from '@angular/common';
import { toSignal } from '@angular/core/rxjs-interop';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { catchError, forkJoin, map, merge, of, Subject, switchMap, timer } from 'rxjs';
import { MatCardModule } from '@angular/material/card';
import { MatTableModule } from '@angular/material/table';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatSelectModule } from '@angular/material/select';
import { MatSlideToggleModule } from '@angular/material/slide-toggle';
import { MatTooltipModule } from '@angular/material/tooltip';

import { DispatchApi } from '../data/dispatch.api';
import {
  AMBULANCE_TYPE_LABELS,
  Ambulance,
  AmbulanceType,
  DEFAULT_TUNIS_POSITION,
  DISPATCH_STATUS_LABELS,
  Dispatch,
  DispatchStats,
  DispatchStatus,
  NEXT_DISPATCH_ACTIONS,
  SEVERITY_LABELS,
  SeverityLevel,
  isActiveDispatch,
} from '../data/dispatch.models';
import { DispatchStatusChip } from '../components/dispatch-status-chip';
import { PatientContextService } from '../../../core/services/patient-context.service';
import { NotificationService } from '../../../core/services/notification.service';

interface CenterSnapshot {
  dispatches: Dispatch[];
  ambulances: Ambulance[];
  stats: DispatchStats | null;
  unreachable: boolean;
}

/** Opérateur : centre d'affectation, suivi des missions et statistiques de la flotte */
@Component({
  selector: 'app-dispatch-center',
  imports: [
    DatePipe,
    DecimalPipe,
    ReactiveFormsModule,
    MatCardModule,
    MatTableModule,
    MatButtonModule,
    MatIconModule,
    MatFormFieldModule,
    MatInputModule,
    MatSelectModule,
    MatSlideToggleModule,
    MatTooltipModule,
    DispatchStatusChip,
  ],
  templateUrl: './dispatch-center.html',
  styleUrl: './dispatch-center.scss',
})
export class DispatchCenter {
  private readonly api = inject(DispatchApi);
  private readonly notify = inject(NotificationService);
  private readonly patientContext = inject(PatientContextService);
  private readonly fb = inject(FormBuilder);

  protected readonly severityLabels: Record<string, string> = SEVERITY_LABELS;
  protected readonly severities = Object.keys(SEVERITY_LABELS) as SeverityLevel[];
  protected readonly typeLabels: Record<string, string> = AMBULANCE_TYPE_LABELS;
  protected readonly types: AmbulanceType[] = ['BASIC', 'MEDICALIZED'];
  protected readonly statusLabels: Record<string, string> = DISPATCH_STATUS_LABELS;
  protected readonly statuses = Object.keys(DISPATCH_STATUS_LABELS) as DispatchStatus[];

  protected readonly columns = [
    'id',
    'patient',
    'ambulance',
    'hospital',
    'severity',
    'eta',
    'status',
    'actions',
  ];

  private readonly reload$ = new Subject<void>();
  protected readonly showForm = signal(false);
  protected readonly manualMode = signal(false);
  protected readonly activeOnly = signal(true);
  protected readonly statusFilter = signal<DispatchStatus | 'ALL'>('ALL');
  protected readonly saving = signal(false);

  protected readonly form = this.fb.nonNullable.group({
    patientId: [this.patientContext.patientId(), [Validators.required, Validators.min(1)]],
    incidentId: [null as number | null],
    ambulanceId: [null as number | null],
    pickupLat: [DEFAULT_TUNIS_POSITION.latitude, [Validators.required, Validators.min(-90), Validators.max(90)]],
    pickupLng: [DEFAULT_TUNIS_POSITION.longitude, [Validators.required, Validators.min(-180), Validators.max(180)]],
    patientAddress: [''],
    severity: ['HIGH' as SeverityLevel, Validators.required],
    requiredType: ['BASIC' as AmbulanceType],
    requiredSpecialty: ['GENERAL_EMERGENCY'],
  });

  private readonly snapshot = toSignal(
    merge(timer(0, 10_000), this.reload$).pipe(
      switchMap(() =>
        forkJoin({
          dispatches: this.api.getDispatches(),
          ambulances: this.api.getAmbulances(),
          stats: this.api.getStats(),
        }).pipe(
          map((res): CenterSnapshot => ({ ...res, unreachable: false })),
          catchError(() =>
            of<CenterSnapshot>({ dispatches: [], ambulances: [], stats: null, unreachable: true }),
          ),
        ),
      ),
    ),
    { initialValue: { dispatches: [], ambulances: [], stats: null, unreachable: false } },
  );

  protected readonly unreachable = computed(() => this.snapshot().unreachable);
  protected readonly stats = computed(() => this.snapshot().stats);
  protected readonly availableAmbulances = computed(() =>
    this.snapshot().ambulances.filter((a) => a.status === 'AVAILABLE'),
  );

  protected readonly dispatches = computed(() => {
    const all = this.snapshot().dispatches;
    const onlyActive = this.activeOnly();
    const filterStatus = this.statusFilter();
    return all.filter((d) => {
      if (filterStatus !== 'ALL') return d.status === filterStatus;
      return !onlyActive || isActiveDispatch(d.status);
    });
  });

  protected toggleForm(): void {
    this.showForm.update((v) => !v);
    if (this.showForm()) {
      this.form.patchValue({ patientId: this.patientContext.patientId() });
    }
  }

  protected submitDispatch(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    const raw = this.form.getRawValue();
    if (this.manualMode() && !raw.ambulanceId) {
      this.notify.error(null, 'Choisissez une ambulance disponible pour une affectation manuelle');
      return;
    }

    this.saving.set(true);
    const req$ = this.manualMode()
      ? this.api.manualDispatch({
          patientId: raw.patientId,
          ambulanceId: raw.ambulanceId!,
          incidentId: raw.incidentId,
          pickupLat: raw.pickupLat,
          pickupLng: raw.pickupLng,
          patientAddress: raw.patientAddress || null,
          severity: raw.severity,
          requiredSpecialty: raw.requiredSpecialty || null,
        })
      : this.api.autoDispatch({
          patientId: raw.patientId,
          incidentId: raw.incidentId,
          pickupLat: raw.pickupLat,
          pickupLng: raw.pickupLng,
          patientAddress: raw.patientAddress || null,
          severity: raw.severity,
          requiredType: raw.requiredType,
          requiredSpecialty: raw.requiredSpecialty || null,
        });

    req$.subscribe({
      next: (created) => {
        this.notify.success(
          `Mission #${created.id} créée (${created.ambulance?.plateNumber ?? 'ambulance'} → ${created.hospital?.name ?? 'hôpital'})`,
        );
        this.saving.set(false);
        this.showForm.set(false);
        this.reload$.next();
      },
      error: (err) => {
        this.notify.error(err, 'Impossible de créer la mission');
        this.saving.set(false);
      },
    });
  }

  protected primaryNextAction(d: Dispatch) {
    return NEXT_DISPATCH_ACTIONS[d.status][0] ?? null;
  }

  protected advance(d: Dispatch, status: DispatchStatus): void {
    this.api.updateDispatchStatus(d.id, status).subscribe({
      next: () => {
        this.notify.success(`Mission #${d.id} : ${DISPATCH_STATUS_LABELS[status]}`);
        this.reload$.next();
      },
      error: (err) => this.notify.error(err, 'Transition impossible'),
    });
  }

  protected reassign(d: Dispatch, newAmbulanceId: number): void {
    this.api.reassignAmbulance(d.id, newAmbulanceId).subscribe({
      next: (updated) => {
        this.notify.success(`Mission #${d.id} réaffectée à ${updated.ambulance?.plateNumber ?? newAmbulanceId}`);
        this.reload$.next();
      },
      error: (err) => this.notify.error(err, 'Réaffectation impossible'),
    });
  }

  protected cancel(d: Dispatch): void {
    const reason = prompt(`Motif d'annulation pour la mission #${d.id} :`, 'Annulation par l\'opérateur');
    if (reason === null || !reason.trim()) return;
    this.api.cancelDispatch(d.id, reason.trim()).subscribe({
      next: () => {
        this.notify.success(`Mission #${d.id} annulée et ambulance libérée`);
        this.reload$.next();
      },
      error: (err) => this.notify.error(err, 'Annulation impossible'),
    });
  }

  protected canReassign(d: Dispatch): boolean {
    return d.status === 'ASSIGNED' || d.status === 'EN_ROUTE';
  }

  protected canCancel(d: Dispatch): boolean {
    return isActiveDispatch(d.status) && d.status !== 'AT_HOSPITAL';
  }
}
