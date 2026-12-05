import { Component, computed, inject } from '@angular/core';
import { DatePipe } from '@angular/common';
import { toObservable, toSignal } from '@angular/core/rxjs-interop';
import { RouterLink } from '@angular/router';
import { catchError, combineLatest, forkJoin, map, of, switchMap, timer } from 'rxjs';
import { MatCardModule } from '@angular/material/card';
import { MatIconModule } from '@angular/material/icon';
import { MatButtonModule } from '@angular/material/button';

import { HealthMonitoringApi } from '../data/health-monitoring.api';
import { ANOMALY_LABELS, DEFAULT_THRESHOLDS, Measurement, SEVERITY_LABELS } from '../data/health-monitoring.models';
import { PatientContextService } from '../../../core/services/patient-context.service';
import { LineChart } from '../../../shared/line-chart';
import { VitalCard } from '../components/vital-card';

const REFRESH_MS = 5000;
const HISTORY_MINUTES = 60;

/** Espace famille : signes vitaux du patient, rafraîchis toutes les 5 secondes */
@Component({
  selector: 'app-vitals-dashboard',
  imports: [DatePipe, RouterLink, MatCardModule, MatIconModule, MatButtonModule, LineChart, VitalCard],
  templateUrl: './vitals-dashboard.html',
  styleUrl: './vitals-dashboard.scss',
})
export class VitalsDashboard {
  private readonly api = inject(HealthMonitoringApi);
  protected readonly patientId = inject(PatientContextService).patientId;
  protected readonly anomalyLabels = ANOMALY_LABELS;
  protected readonly severityLabels = SEVERITY_LABELS;

  /** Mesures, seuils et anomalies du patient, rechargés à chaque changement de patient et toutes les 5 s */
  private readonly snapshot = toSignal(
    combineLatest([toObservable(this.patientId), timer(0, REFRESH_MS)]).pipe(
      switchMap(([patientId]) => forkJoin({
        measurements: this.api.getMeasurements(patientId, new Date(Date.now() - HISTORY_MINUTES * 60_000))
          .pipe(catchError(() => of(null))),
        thresholds: this.api.getThresholds(patientId).pipe(
          map((t) => ({ ...t, custom: true })),
          catchError(() => of({ ...DEFAULT_THRESHOLDS, custom: false }))),
        anomalies: this.api.getAnomalies(patientId).pipe(catchError(() => of([]))),
      })),
    ),
  );

  protected readonly loading = computed(() => this.snapshot() === undefined);
  protected readonly unreachable = computed(() => this.snapshot()?.measurements === null);
  protected readonly thresholds = computed(() => this.snapshot()?.thresholds ?? { ...DEFAULT_THRESHOLDS, custom: false });

  /** L'API renvoie les mesures de la plus récente à la plus ancienne */
  private readonly measurements = computed(() => this.snapshot()?.measurements ?? []);
  protected readonly latest = computed<Measurement | null>(() => this.measurements()[0] ?? null);
  private readonly chronological = computed(() => [...this.measurements()].reverse());

  protected readonly labels = computed(() =>
    this.chronological().map((m) => new Date(m.timestamp).toLocaleTimeString('fr-FR')));
  protected readonly heartRates = computed(() => this.chronological().map((m) => m.heartRate));
  protected readonly spo2Values = computed(() => this.chronological().map((m) => m.spo2));
  protected readonly temperatures = computed(() => this.chronological().map((m) => m.temperature));

  protected readonly recentAnomalies = computed(() => (this.snapshot()?.anomalies ?? []).slice(0, 5));
  protected readonly openAlert = computed(() => {
    const last = this.recentAnomalies()[0];
    // alerte affichée en bandeau si elle date de moins de 10 minutes
    return last && Date.now() - new Date(last.detectedAt).getTime() < 10 * 60_000 ? last : null;
  });
}
