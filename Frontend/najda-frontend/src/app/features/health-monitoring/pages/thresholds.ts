import { Component, effect, inject, signal } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { DatePipe } from '@angular/common';
import { AbstractControl, FormBuilder, ReactiveFormsModule, ValidationErrors, Validators } from '@angular/forms';
import { HttpErrorResponse } from '@angular/common/http';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';

import { HealthMonitoringApi } from '../data/health-monitoring.api';
import { DEFAULT_THRESHOLDS } from '../data/health-monitoring.models';
import { PatientContextService } from '../../../core/services/patient-context.service';
import { NotificationService } from '../../../core/services/notification.service';
import { PageHeader } from '../../../shared/ui/page-header';
import { Badge } from '../../../shared/ui/badge';

/** Le minimum doit rester strictement inférieur au maximum (pouls et température) */
function minBelowMax(control: AbstractControl): ValidationErrors | null {
  const v = control.value as Record<string, number>;
  const errors: ValidationErrors = {};
  if (v['minHeartRate'] >= v['maxHeartRate']) {
    errors['heartRateOrder'] = true;
  }
  if (v['minTemperature'] >= v['maxTemperature']) {
    errors['temperatureOrder'] = true;
  }
  return Object.keys(errors).length ? errors : null;
}

/** Seuils vitaux personnalisés d'un patient (utilisés par la détection des anomalies) */
@Component({
  selector: 'app-thresholds',
  imports: [
    DatePipe, ReactiveFormsModule, MatButtonModule, MatIconModule, MatFormFieldModule, MatInputModule, PageHeader, Badge,
  ],
  template: `
    <div class="page">
      <app-page-header title="Seuils vitaux" subtitle="Configuration personnalisée des seuils de surveillance.">
        <span class="patient-chip"><mat-icon>person</mat-icon> Patient #{{ patientId() }}</span>
        @if (custom()) {
          <app-badge tone="coral" icon="tune">Personnalisés le {{ updatedAt() | date: 'dd/MM/yyyy' }}</app-badge>
        } @else {
          <app-badge tone="neutral" icon="settings_backup_restore">Valeurs par défaut</app-badge>
        }
      </app-page-header>

      <div class="layout">
        <form [formGroup]="form" (ngSubmit)="save()" class="groups">
          <!-- Fréquence cardiaque -->
          <section class="group hr">
            <div class="group-head">
              <span class="g-icon"><mat-icon>favorite</mat-icon></span>
              <div>
                <h2 class="n-card-title">Fréquence cardiaque</h2>
                <p class="n-card-sub">Une alerte est créée en dehors de cette plage.</p>
              </div>
            </div>
            <div class="inputs">
              <div class="field">
                <label for="minHr">Pouls minimum</label>
                <mat-form-field appearance="outline" class="big soft">
                  <input id="minHr" matInput type="number" formControlName="minHeartRate">
                  <span matTextSuffix>bpm</span>
                  <mat-error>Entre 20 et 250 bpm.</mat-error>
                </mat-form-field>
              </div>
              <div class="field">
                <label for="maxHr">Pouls maximum</label>
                <mat-form-field appearance="outline" class="big soft">
                  <input id="maxHr" matInput type="number" formControlName="maxHeartRate">
                  <span matTextSuffix>bpm</span>
                  <mat-error>Entre 20 et 250 bpm.</mat-error>
                </mat-form-field>
              </div>
            </div>
            <div class="ruler" aria-hidden="true">
              <div class="track">
                <div class="band" [style.left.%]="pct(v().minHeartRate, 30, 180)" [style.right.%]="100 - pct(v().maxHeartRate, 30, 180)"></div>
              </div>
              <div class="ticks"><span>30</span><span>60</span><span>90</span><span>120</span><span>150</span><span>180</span></div>
              <p class="ruler-caption">Zone normale : {{ v().minHeartRate }} – {{ v().maxHeartRate }} bpm</p>
            </div>
            @if (form.hasError('heartRateOrder')) {
              <p class="order-error"><mat-icon>error</mat-icon> Le pouls minimum doit être inférieur au pouls maximum.</p>
            }
          </section>

          <!-- SpO2 -->
          <section class="group spo2">
            <div class="group-head">
              <span class="g-icon"><mat-icon>spo2</mat-icon></span>
              <div>
                <h2 class="n-card-title">Saturation en oxygène</h2>
                <p class="n-card-sub">Une alerte est créée sous cette valeur.</p>
              </div>
            </div>
            <div class="inputs">
              <div class="field">
                <label for="minSpo2">SpO2 minimum</label>
                <mat-form-field appearance="outline" class="big soft">
                  <input id="minSpo2" matInput type="number" formControlName="minSpo2">
                  <span matTextSuffix>%</span>
                  <mat-error>Entre 50 et 100 %.</mat-error>
                </mat-form-field>
              </div>
            </div>
            <div class="ruler" aria-hidden="true">
              <div class="track">
                <div class="band" [style.left.%]="pct(v().minSpo2, 80, 100)" style="right: 0"></div>
              </div>
              <div class="ticks"><span>80</span><span>85</span><span>90</span><span>95</span><span>100</span></div>
              <p class="ruler-caption">Zone normale : {{ v().minSpo2 }} et plus %</p>
            </div>

          </section>

          <!-- Température -->
          <section class="group temp">
            <div class="group-head">
              <span class="g-icon"><mat-icon>device_thermostat</mat-icon></span>
              <div>
                <h2 class="n-card-title">Température</h2>
                <p class="n-card-sub">Une alerte est créée en dehors de cette plage.</p>
              </div>
            </div>
            <div class="inputs">
              <div class="field">
                <label for="minTemp">Température minimum</label>
                <mat-form-field appearance="outline" class="big soft">
                  <input id="minTemp" matInput type="number" step="0.1" formControlName="minTemperature">
                  <span matTextSuffix>°C</span>
                  <mat-error>Entre 30 et 42 °C.</mat-error>
                </mat-form-field>
              </div>
              <div class="field">
                <label for="maxTemp">Température maximum</label>
                <mat-form-field appearance="outline" class="big soft">
                  <input id="maxTemp" matInput type="number" step="0.1" formControlName="maxTemperature">
                  <span matTextSuffix>°C</span>
                  <mat-error>Entre 30 et 42 °C.</mat-error>
                </mat-form-field>
              </div>
            </div>
            <div class="ruler" aria-hidden="true">
              <div class="track">
                <div class="band" [style.left.%]="pct(v().minTemperature, 33, 41)" [style.right.%]="100 - pct(v().maxTemperature, 33, 41)"></div>
              </div>
              <div class="ticks"><span>33</span><span>35</span><span>37</span><span>39</span><span>41</span></div>
              <p class="ruler-caption">Zone normale : {{ v().minTemperature }} – {{ v().maxTemperature }} °C</p>
            </div>
            @if (form.hasError('temperatureOrder')) {
              <p class="order-error"><mat-icon>error</mat-icon> La température minimum doit être inférieure à la maximum.</p>
            }
          </section>

          <div class="actions">
            <button class="btn-ghost" type="button" (click)="resetDefaults()" [disabled]="saving()">
              <mat-icon>settings_backup_restore</mat-icon> Valeurs par défaut
            </button>
            <button class="btn-main" type="submit" [disabled]="saving()">
              <mat-icon>check</mat-icon> Enregistrer
            </button>
          </div>
        </form>

        <aside class="side">
          <section class="info">
            <h2 class="n-card-title">Comment la détection fonctionne</h2>
            <ul>
              <li><mat-icon>monitor_heart</mat-icon><span>Un signe vital anormal est signalé après <strong>3 mesures consécutives</strong> hors seuil.</span></li>
              <li><mat-icon>personal_injury</mat-icon><span>Une chute est signalée <strong>immédiatement</strong> (accélération ≥ 3 g).</span></li>
              <li><mat-icon>timer</mat-icon><span>Pas de nouvelle alerte du même type pendant <strong>5 minutes</strong>, sauf si la gravité augmente.</span></li>
            </ul>
          </section>
          <section class="note">
            <mat-icon>info</mat-icon>
            <p>Ces seuils sont configurables pour chaque patient. Ils doivent être <strong>validés par un médecin</strong>
              avant toute utilisation en production.</p>
          </section>
        </aside>
      </div>
    </div>
  `,
  styles: `
    .patient-chip {
      display: inline-flex; align-items: center; gap: 6px; height: 32px; padding: 0 12px; border-radius: 999px;
      background: #fff; border: 1px solid var(--najda-border); font-size: 12px; font-weight: 500;
    }
    .patient-chip mat-icon { font-size: 16px; width: 16px; height: 16px; }
    .layout { display: grid; grid-template-columns: minmax(0, 8fr) minmax(0, 4fr); gap: var(--gap-sm); align-items: start; }
    .groups { display: flex; flex-direction: column; gap: var(--gap-sm); }
    .group {
      --tone: var(--najda-coral); --tone-bg: var(--najda-coral-soft);
      padding: 22px 24px; border-radius: 24px; border: 1px solid var(--najda-border);
      background: linear-gradient(120deg, var(--tone-bg) 0%, #ffffff 46%); box-shadow: var(--shadow);
    }
    .group.hr { --tone: var(--vital-hr); --tone-bg: var(--vital-hr-bg); }
    .group.spo2 { --tone: var(--vital-spo2); --tone-bg: var(--vital-spo2-bg); }
    .group.temp { --tone: var(--vital-temp); --tone-bg: var(--vital-temp-bg); }
    .group-head { display: flex; align-items: center; gap: 14px; margin-bottom: 18px; }
    .g-icon {
      display: inline-flex; align-items: center; justify-content: center; width: 46px; height: 46px; border-radius: 15px;
      background: var(--tone); color: #fff; box-shadow: 0 8px 18px color-mix(in srgb, var(--tone) 35%, transparent);
    }
    .g-icon mat-icon { font-variation-settings: 'FILL' 1; }
    .field > label { font-size: 12px; font-weight: 600; color: var(--najda-muted); }
    .ruler { margin-top: 6px; }
    .track { position: relative; height: 10px; border-radius: 999px; background: #eeedeb; }
    .band {
      position: absolute; top: 0; bottom: 0; border-radius: 999px; background: var(--tone);
      box-shadow: 0 0 0 3px color-mix(in srgb, var(--tone) 18%, transparent); transition: left 0.2s, right 0.2s;
    }
    .ticks { display: flex; justify-content: space-between; margin-top: 6px; font-size: 11px; color: var(--najda-muted); }
    .ruler-caption { margin: 6px 0 0; font-size: 12px; color: var(--najda-text); font-weight: 500; }
    .inputs { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 16px; }
    .big { --mat-form-field-container-height: 56px; }
    .big input { font-size: 22px; font-weight: 700; }
    .big [matTextSuffix] { font-size: 14px; color: var(--najda-muted); }
    .order-error { display: flex; align-items: center; gap: 6px; margin: 4px 0 0; color: var(--sev-critical); font-size: 13px; }
    .order-error mat-icon { font-size: 18px; width: 18px; height: 18px; }
    .actions { display: flex; justify-content: flex-end; gap: 10px; margin-top: 4px; }
    .side { display: flex; flex-direction: column; gap: var(--gap-sm); position: sticky; top: 90px; }
    .info {
      padding: 22px; border-radius: 24px; background: linear-gradient(160deg, var(--najda-coral-soft) 0%, #fff 60%);
      border: 1px solid #fbe6df; box-shadow: var(--shadow);
    }
    .info ul { list-style: none; margin: 14px 0 0; padding: 0; display: flex; flex-direction: column; gap: 14px; }
    .info li { display: flex; gap: 12px; font-size: 13px; line-height: 1.5; }
    .info li mat-icon { flex: none; color: var(--najda-coral); background: #fff; border-radius: 10px; padding: 6px; box-sizing: content-box; font-size: 20px; width: 20px; height: 20px; }
    .note {
      display: flex; gap: 10px; padding: 14px 16px; border-radius: var(--radius); background: var(--sev-low-bg);
      color: #2f5f96; font-size: 13px; line-height: 1.5;
    }
    .note mat-icon { flex: none; font-size: 20px; width: 20px; height: 20px; }
    .note p { margin: 0; }
    @media (max-width: 1180px) { .layout { grid-template-columns: 1fr; } .side { position: static; } }
    @media (max-width: 640px) { .inputs { grid-template-columns: 1fr; } }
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
  }, { validators: minBelowMax });

  /** Valeurs saisies, pour dessiner les réglettes en direct */
  protected readonly v = toSignal(this.form.valueChanges, { initialValue: this.form.getRawValue() });

  /** Position (en %) d'une valeur sur l'échelle d'une réglette */
  protected pct(value: number | null | undefined, lo: number, hi: number): number {
    const v = Number(value ?? lo);
    return Math.min(100, Math.max(0, ((v - lo) / (hi - lo)) * 100));
  }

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

  /** Revient aux seuils par défaut : supprime les seuils personnalisés du patient s'il en a */
  protected resetDefaults(): void {
    if (!this.custom()) {
      this.form.reset(DEFAULT_THRESHOLDS);
      return;
    }
    this.saving.set(true);
    this.api.deleteThresholds(this.patientId()).subscribe({
      next: () => {
        this.form.reset(DEFAULT_THRESHOLDS);
        this.custom.set(false);
        this.updatedAt.set(undefined);
        this.saving.set(false);
        this.notify.success('Seuils par défaut rétablis');
      },
      error: (err) => {
        this.notify.error(err, 'Impossible de rétablir les seuils par défaut');
        this.saving.set(false);
      },
    });
  }

  protected save(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      this.notify.error(null, 'Corrigez les valeurs signalées avant d\'enregistrer');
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
