import { Component, effect, inject, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { HttpErrorResponse } from '@angular/common/http';
import { MatCardModule } from '@angular/material/card';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';

import { HealthMonitoringApi } from '../data/health-monitoring.api';
import { DEFAULT_THRESHOLDS } from '../data/health-monitoring.models';
import { PatientContextService } from '../../../core/services/patient-context.service';
import { NotificationService } from '../../../core/services/notification.service';

/** Seuils vitaux personnalisés d'un patient (utilisés par la détection des anomalies) */
@Component({
  selector: 'app-thresholds',
  imports: [DatePipe, ReactiveFormsModule, MatCardModule, MatButtonModule, MatIconModule, MatFormFieldModule, MatInputModule],
  template: `
    <div class="page">
      <div class="page-header">
        <div>
          <h1>Seuils vitaux — patient n°{{ patientId() }}</h1>
          <p>Une anomalie est détectée après 3 mesures consécutives hors de ces seuils</p>
        </div>
      </div>

      <mat-card appearance="outlined" class="card">
        <p class="status">
          @if (custom()) {
            <mat-icon>tune</mat-icon> Seuils personnalisés · modifiés le {{ updatedAt() | date: 'dd/MM/yyyy HH:mm' }}
          } @else {
            <mat-icon>info</mat-icon> Ce patient utilise les seuils par défaut
          }
        </p>

        <form [formGroup]="form" (ngSubmit)="save()">
          <h2><mat-icon>favorite</mat-icon> Fréquence cardiaque (bpm)</h2>
          <div class="row">
            <mat-form-field appearance="outline">
              <mat-label>Minimum</mat-label>
              <input matInput type="number" formControlName="minHeartRate">
            </mat-form-field>
            <mat-form-field appearance="outline">
              <mat-label>Maximum</mat-label>
              <input matInput type="number" formControlName="maxHeartRate">
            </mat-form-field>
          </div>

          <h2><mat-icon>spo2</mat-icon> Saturation en oxygène (%)</h2>
          <div class="row">
            <mat-form-field appearance="outline">
              <mat-label>Minimum</mat-label>
              <input matInput type="number" formControlName="minSpo2">
            </mat-form-field>
          </div>

          <h2><mat-icon>device_thermostat</mat-icon> Température (°C)</h2>
          <div class="row">
            <mat-form-field appearance="outline">
              <mat-label>Minimum</mat-label>
              <input matInput type="number" step="0.1" formControlName="minTemperature">
            </mat-form-field>
            <mat-form-field appearance="outline">
              <mat-label>Maximum</mat-label>
              <input matInput type="number" step="0.1" formControlName="maxTemperature">
            </mat-form-field>
          </div>

          @if (form.invalid && form.touched) {
            <p class="error">Valeurs hors limites : pouls 20–250, SpO2 50–100, température 30–42.</p>
          }

          <div class="actions">
            <button mat-stroked-button type="button" (click)="resetDefaults()">Valeurs par défaut</button>
            <button mat-flat-button type="submit" [disabled]="saving()">
              <mat-icon>save</mat-icon> Enregistrer
            </button>
          </div>
        </form>
      </mat-card>
    </div>
  `,
  styles: `
    .card { padding: 24px; max-width: 640px; }
    .status { display: flex; align-items: center; gap: 8px; color: var(--najda-muted); margin: 0 0 16px; }
    h2 { display: flex; align-items: center; gap: 8px; font-size: 15px; font-weight: 500; margin: 8px 0; }
    .row { display: flex; gap: 12px; }
    .row mat-form-field { flex: 1; }
    .error { color: var(--najda-danger); font-size: 13px; }
    .actions { display: flex; justify-content: flex-end; gap: 12px; margin-top: 8px; }
  `,
})
export class Thresholds {
  private readonly api = inject(HealthMonitoringApi);
  private readonly notify = inject(NotificationService);
  protected readonly patientId = inject(PatientContextService).patientId;

  protected readonly custom = signal(false);
  protected readonly updatedAt = signal<string | undefined>(undefined);
  protected readonly saving = signal(false);

  protected readonly form = inject(FormBuilder).nonNullable.group({
    minHeartRate: [DEFAULT_THRESHOLDS.minHeartRate, [Validators.required, Validators.min(20), Validators.max(250)]],
    maxHeartRate: [DEFAULT_THRESHOLDS.maxHeartRate, [Validators.required, Validators.min(20), Validators.max(250)]],
    minSpo2: [DEFAULT_THRESHOLDS.minSpo2, [Validators.required, Validators.min(50), Validators.max(100)]],
    minTemperature: [DEFAULT_THRESHOLDS.minTemperature, [Validators.required, Validators.min(30), Validators.max(42)]],
    maxTemperature: [DEFAULT_THRESHOLDS.maxTemperature, [Validators.required, Validators.min(30), Validators.max(42)]],
  });

  constructor() {
    // recharge les seuils quand on change de patient dans la barre du haut
    effect(() => this.load(this.patientId()));
  }

  private load(patientId: number): void {
    this.api.getThresholds(patientId).subscribe({
      next: (t) => {
        this.form.reset(t);
        this.custom.set(true);
        this.updatedAt.set(t.updatedAt);
      },
      error: (err: HttpErrorResponse) => {
        this.form.reset(DEFAULT_THRESHOLDS);
        this.custom.set(false);
        if (err.status !== 404) {
          this.notify.error(err, 'Impossible de charger les seuils');
        }
      },
    });
  }

  protected resetDefaults(): void {
    this.form.reset(DEFAULT_THRESHOLDS);
    this.form.markAsDirty();
  }

  protected save(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    this.saving.set(true);
    this.api.saveThresholds(this.patientId(), this.form.getRawValue()).subscribe({
      next: (t) => {
        this.notify.success('Seuils enregistrés');
        this.custom.set(true);
        this.updatedAt.set(t.updatedAt);
        this.saving.set(false);
      },
      error: (err) => {
        this.notify.error(err, 'Impossible d\'enregistrer les seuils');
        this.saving.set(false);
      },
    });
  }
}
