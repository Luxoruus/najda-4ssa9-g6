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
  AMBULANCE_STATUS_LABELS,
  AMBULANCE_TYPE_LABELS,
  Ambulance,
  AmbulanceStatus,
  AmbulanceType,
  Crew,
  DEFAULT_TUNIS_POSITION,
  NearestAmbulance,
} from '../data/dispatch.models';
import { AmbulanceStatusChip } from '../components/dispatch-status-chip';
import { NotificationService } from '../../../core/services/notification.service';

interface FleetSnapshot {
  ambulances: Ambulance[];
  crews: Crew[];
  unreachable: boolean;
}

/** Administration : gestion de la flotte d'ambulances et recherche géographique de proximité */
@Component({
  selector: 'app-ambulance-fleet',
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
    AmbulanceStatusChip,
  ],
  templateUrl: './ambulance-fleet.html',
  styleUrl: './ambulance-fleet.scss',
})
export class AmbulanceFleet {
  private readonly api = inject(DispatchApi);
  private readonly notify = inject(NotificationService);
  private readonly fb = inject(FormBuilder);

  protected readonly statusLabels: Record<string, string> = AMBULANCE_STATUS_LABELS;
  protected readonly statuses: AmbulanceStatus[] = ['AVAILABLE', 'BUSY', 'OFFLINE'];
  protected readonly typeLabels: Record<string, string> = AMBULANCE_TYPE_LABELS;
  protected readonly types: AmbulanceType[] = ['BASIC', 'MEDICALIZED'];
  protected readonly columns = ['plateNumber', 'type', 'status', 'baseName', 'location', 'crew', 'actions'];

  private readonly reload$ = new Subject<void>();
  protected readonly showForm = signal(false);
  protected readonly showNearest = signal(false);
  protected readonly editingId = signal<number | null>(null);
  protected readonly statusFilter = signal<AmbulanceStatus | 'ALL'>('ALL');
  protected readonly typeFilter = signal<AmbulanceType | 'ALL'>('ALL');
  protected readonly saving = signal(false);
  protected readonly nearestResults = signal<NearestAmbulance[] | null>(null);

  protected readonly form = this.fb.nonNullable.group({
    plateNumber: ['', Validators.required],
    type: ['BASIC' as AmbulanceType, Validators.required],
    status: ['AVAILABLE' as AmbulanceStatus, Validators.required],
    baseName: ['', Validators.required],
    latitude: [DEFAULT_TUNIS_POSITION.latitude, [Validators.required, Validators.min(-90), Validators.max(90)]],
    longitude: [DEFAULT_TUNIS_POSITION.longitude, [Validators.required, Validators.min(-180), Validators.max(180)]],
    crewId: [null as number | null],
  });

  protected readonly nearestForm = this.fb.nonNullable.group({
    lat: [DEFAULT_TUNIS_POSITION.latitude, [Validators.required, Validators.min(-90), Validators.max(90)]],
    lng: [DEFAULT_TUNIS_POSITION.longitude, [Validators.required, Validators.min(-180), Validators.max(180)]],
    radiusKm: [25, [Validators.required, Validators.min(1)]],
    type: ['' as AmbulanceType | ''],
    onlyWithActiveCrew: [true],
  });

  private readonly snapshot = toSignal(
    merge(timer(0, 15_000), this.reload$).pipe(
      switchMap(() =>
        forkJoin({
          ambulances: this.api.getAmbulances(),
          crews: this.api.getCrews(),
        }).pipe(
          map((res): FleetSnapshot => ({ ...res, unreachable: false })),
          catchError(() => of<FleetSnapshot>({ ambulances: [], crews: [], unreachable: true })),
        ),
      ),
    ),
    { initialValue: { ambulances: [], crews: [], unreachable: false } },
  );

  protected readonly unreachable = computed(() => this.snapshot().unreachable);
  protected readonly crews = computed(() => this.snapshot().crews);

  protected readonly ambulances = computed(() => {
    const sf = this.statusFilter();
    const tf = this.typeFilter();
    return this.snapshot().ambulances.filter((a) => {
      if (sf !== 'ALL' && a.status !== sf) return false;
      if (tf !== 'ALL' && a.type !== tf) return false;
      return true;
    });
  });

  protected openCreate(): void {
    this.editingId.set(null);
    this.form.reset({
      plateNumber: '',
      type: 'BASIC',
      status: 'AVAILABLE',
      baseName: '',
      latitude: DEFAULT_TUNIS_POSITION.latitude,
      longitude: DEFAULT_TUNIS_POSITION.longitude,
      crewId: null,
    });
    this.showForm.set(true);
  }

  protected openEdit(amb: Ambulance): void {
    this.editingId.set(amb.id);
    this.form.reset({
      plateNumber: amb.plateNumber,
      type: amb.type,
      status: amb.status,
      baseName: amb.baseName,
      latitude: amb.latitude ?? DEFAULT_TUNIS_POSITION.latitude,
      longitude: amb.longitude ?? DEFAULT_TUNIS_POSITION.longitude,
      crewId: amb.crew?.id ?? null,
    });
    this.showForm.set(true);
  }

  protected save(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    const raw = this.form.getRawValue();
    const payload = {
      plateNumber: raw.plateNumber.trim(),
      type: raw.type,
      status: raw.status,
      baseName: raw.baseName.trim(),
      latitude: raw.latitude,
      longitude: raw.longitude,
      crewId: raw.crewId ?? 0,
    };

    this.saving.set(true);
    const id = this.editingId();
    const req$ = id ? this.api.updateAmbulance(id, payload) : this.api.createAmbulance(payload);
    req$.subscribe({
      next: (saved) => {
        this.notify.success(`Ambulance ${saved.plateNumber} enregistrée`);
        this.saving.set(false);
        this.showForm.set(false);
        this.reload$.next();
      },
      error: (err) => {
        this.notify.error(err, 'Impossible d\'enregistrer l\'ambulance');
        this.saving.set(false);
      },
    });
  }

  protected toggleAvailability(amb: Ambulance): void {
    const next: AmbulanceStatus = amb.status === 'AVAILABLE' ? 'OFFLINE' : 'AVAILABLE';
    this.api.updateAmbulanceStatus(amb.id, next).subscribe({
      next: () => {
        this.notify.success(`${amb.plateNumber} : ${AMBULANCE_STATUS_LABELS[next]}`);
        this.reload$.next();
      },
      error: (err) => this.notify.error(err, 'Changement de statut impossible'),
    });
  }

  protected remove(amb: Ambulance): void {
    if (!confirm(`Supprimer l'ambulance ${amb.plateNumber} ?`)) return;
    this.api.deleteAmbulance(amb.id).subscribe({
      next: () => {
        this.notify.success(`Ambulance ${amb.plateNumber} supprimée`);
        this.reload$.next();
      },
      error: (err) => this.notify.error(err, 'Suppression impossible'),
    });
  }

  protected searchNearest(): void {
    if (this.nearestForm.invalid) return;
    const raw = this.nearestForm.getRawValue();
    this.api
      .findNearest(raw.lat, raw.lng, raw.radiusKm, raw.type || null, raw.onlyWithActiveCrew)
      .subscribe({
        next: (list) => this.nearestResults.set(list),
        error: (err) => this.notify.error(err, 'Recherche de proximité impossible'),
      });
  }
}
