import { Component, computed, inject } from '@angular/core';
import { DatePipe, DecimalPipe } from '@angular/common';
import { toObservable, toSignal } from '@angular/core/rxjs-interop';
import { RouterLink } from '@angular/router';
import { catchError, forkJoin, map, merge, of, startWith, Subject, switchMap, timer } from 'rxjs';
import { MatIconModule } from '@angular/material/icon';
import { MatButtonModule } from '@angular/material/button';
import { MatTableModule } from '@angular/material/table';
import { MatTooltipModule } from '@angular/material/tooltip';

import { HealthMonitoringApi } from '../data/health-monitoring.api';
import {
  Anomaly, ANOMALY_ICONS, ANOMALY_LABELS, DEFAULT_THRESHOLDS, Device, DEVICE_OFFLINE_AFTER_MS, DEVICE_TYPE_LABELS,
  Measurement, ThresholdRequest, timeAgo,
} from '../data/health-monitoring.models';
import { PatientContextService } from '../../../core/services/patient-context.service';
import { AuthService } from '../../../core/auth/auth.service';
import { LineChart } from '../../../shared/line-chart';
import { PageHeader } from '../../../shared/ui/page-header';
import { MetricCard } from '../../../shared/ui/metric-card';
import { Badge, BadgeTone, SeverityBadge, TransmissionBadge } from '../../../shared/ui/badge';
import { StatePanel } from '../../../shared/ui/state-panel';
import { HeartIllustration } from '../../../shared/ui/heart-illustration';
import { NAJDA_VITAL_ICONS } from '../../../shared/ui/najda-assets';

const REFRESH_MS = 5000;
const HISTORY_MINUTES = 60;
/** Une alerte est considérée « en cours » pendant 10 minutes */
const OPEN_ALERT_MS = 10 * 60_000;
/** Accélération à partir de laquelle le service détecte une chute (DetectionService) */
const FALL_G = 3;

type HealthLevel = 'stable' | 'attention' | 'critical';

/** Espace famille : tableau de bord des signes vitaux, rafraîchi toutes les 5 secondes */
@Component({
  selector: 'app-vitals-dashboard',
  imports: [
    DatePipe, DecimalPipe, RouterLink, MatIconModule, MatButtonModule, MatTableModule, MatTooltipModule,
    LineChart, PageHeader, MetricCard, Badge, SeverityBadge, TransmissionBadge, StatePanel, HeartIllustration,
  ],
  templateUrl: './vitals-dashboard.html',
  styleUrl: './vitals-dashboard.scss',
})
export class VitalsDashboard {
  protected readonly vitalIcons = NAJDA_VITAL_ICONS;
  private readonly api = inject(HealthMonitoringApi);
  protected readonly patientId = inject(PatientContextService).patientId;
  /** les liens vers l'espace administrateur ne sont proposés qu'à un administrateur */
  protected readonly isAdmin = inject(AuthService).isAdmin;
  protected readonly anomalyLabels: Record<string, string> = ANOMALY_LABELS;
  protected readonly anomalyIcons: Record<string, string> = ANOMALY_ICONS;
  protected readonly measurementColumns = ['time', 'heartRate', 'spo2', 'temperature', 'acceleration', 'status'];

  private readonly reload$ = new Subject<void>();

  /**
   * Mesures, seuils et anomalies du patient : rechargés toutes les 5 s, sur « Réessayer »,
   * et remis à zéro (squelettes de chargement) quand on change de patient.
   */
  private readonly snapshot = toSignal(
    toObservable(this.patientId).pipe(
      switchMap((patientId) => merge(timer(0, REFRESH_MS), this.reload$).pipe(
        switchMap(() => forkJoin({
          measurements: this.api.getMeasurements(patientId, new Date(Date.now() - HISTORY_MINUTES * 60_000))
            .pipe(catchError(() => of(null))),
          thresholds: this.api.getThresholds(patientId).pipe(
            map((t) => ({ ...t, custom: t.custom ?? true })),
            catchError(() => of({ ...DEFAULT_THRESHOLDS, custom: false }))),
          anomalies: this.api.getAnomalies(patientId).pipe(catchError(() => of([] as Anomaly[]))),
          devices: this.api.getDevices(patientId).pipe(catchError(() => of([] as Device[]))),
        })),
        map((data) => ({ ...data, fetchedAt: new Date() })),
        startWith(undefined),
      )),
    ),
  );

  // --- États de l'écran ---
  protected readonly loading = computed(() => this.snapshot() === undefined);
  protected readonly unreachable = computed(() => this.snapshot()?.measurements === null);
  protected readonly live = computed(() => !this.loading() && !this.unreachable());
  /** « En direct » seulement si la montre a envoyé des données récemment */
  protected readonly connected = computed(() => this.live() && !!this.lastDataAt() && !this.stale());
  protected readonly lastUpdate = computed(() => this.snapshot()?.fetchedAt ?? null);
  protected readonly thresholds = computed(() => this.snapshot()?.thresholds ?? { ...DEFAULT_THRESHOLDS, custom: false });

  // --- Mesures (l'API les renvoie de la plus récente à la plus ancienne) ---
  private readonly measurements = computed(() => this.snapshot()?.measurements ?? []);
  protected readonly empty = computed(() => this.live() && this.measurements().length === 0);
  protected readonly latest = computed<Measurement | null>(() => this.measurements()[0] ?? null);
  protected readonly recentMeasurements = computed(() => this.measurements().slice(0, 8));
  private readonly chronological = computed(() => [...this.measurements()].reverse());

  protected readonly labels = computed(() =>
    this.chronological().map((m) => new Date(m.timestamp).toLocaleTimeString('fr-FR', { hour: '2-digit', minute: '2-digit' })));
  protected readonly heartRates = computed(() => this.chronological().map((m) => m.heartRate));
  protected readonly spo2Values = computed(() => this.chronological().map((m) => m.spo2));
  protected readonly temperatures = computed(() => this.chronological().map((m) => m.temperature));

  // --- Montre du patient : connexion et données simulées ---
  protected readonly deviceTypeLabels: Record<string, string> = DEVICE_TYPE_LABELS;
  private readonly now = computed(() => this.snapshot()?.fetchedAt.getTime() ?? Date.now());
  /** Appareil qui a envoyé la dernière mesure, sinon l'appareil actif du patient */
  protected readonly device = computed<Device | null>(() => {
    const devices = this.snapshot()?.devices ?? [];
    return devices.find((d) => d.id === this.latest()?.deviceId) ?? devices.find((d) => d.active) ?? null;
  });
  protected readonly simulated = computed(() => this.device()?.type === 'SIMULATOR');
  /** Dernière donnée reçue : dernière mesure de l'heure, sinon dernière communication connue de l'appareil */
  protected readonly lastDataAt = computed(() => this.latest()?.timestamp ?? this.device()?.lastSeenAt ?? null);
  /** La montre n'envoie plus rien depuis plus de 2 minutes : les valeurs affichées ne sont plus actuelles */
  protected readonly stale = computed(() => {
    const at = this.lastDataAt();
    return !!at && this.now() - new Date(at).getTime() > DEVICE_OFFLINE_AFTER_MS;
  });
  protected readonly lastDataAgo = computed(() => timeAgo(this.lastDataAt(), this.now()));

  // --- Statut de chaque constante (dernière mesure comparée aux seuils) ---
  protected readonly hrStatus = computed(() => {
    const v = this.latest()?.heartRate;
    const t = this.thresholds();
    return this.status(v, v != null && (v < t.minHeartRate || v > t.maxHeartRate));
  });
  protected readonly spo2Status = computed(() => {
    const v = this.latest()?.spo2;
    return this.status(v, v != null && v < this.thresholds().minSpo2);
  });
  protected readonly tempStatus = computed(() => {
    const v = this.latest()?.temperature;
    const t = this.thresholds();
    return this.status(v, v != null && (v < t.minTemperature || v > t.maxTemperature));
  });
  protected readonly moveStatus = computed<{ tone: BadgeTone; label: string }>(() => {
    const m = this.latest();
    if (!m || m.acceleration == null) {
      return { tone: 'neutral', label: 'Aucune donnée' };
    }
    return m.fallDetected || m.acceleration >= FALL_G
      ? { tone: 'critical', label: 'Chute' }
      : { tone: 'normal', label: 'Normal' };
  });

  protected readonly hrHint = computed(() => `Seuil : ${this.fr(this.thresholds().minHeartRate)}–${this.fr(this.thresholds().maxHeartRate)} bpm`);
  protected readonly spo2Hint = computed(() => `Seuil : minimum ${this.fr(this.thresholds().minSpo2)} %`);
  protected readonly tempHint = computed(() => `Seuil : ${this.fr(this.thresholds().minTemperature)}–${this.fr(this.thresholds().maxTemperature)} °C`);
  /** g = unité d'accélération (1 g = pesanteur terrestre, 9,81 m/s²), pas des grammes */
  protected readonly moveHint = `1 g = au repos · chute à partir de ${FALL_G} g`;

  /** Pourcentage des mesures de la dernière heure dont toutes les constantes sont dans les seuils */
  protected readonly withinRate = computed(() => {
    const list = this.measurements();
    if (list.length === 0) {
      return null;
    }
    const t = this.thresholds();
    return Math.round((list.filter((m) => this.isWithin(m, t)).length / list.length) * 100);
  });

  // --- Anomalies ---
  private readonly anomalies = computed(() => this.snapshot()?.anomalies ?? []);
  protected readonly recentAlerts = computed(() => this.anomalies().slice(0, 5));
  protected readonly openAlert = computed(() => {
    const last = this.anomalies()[0];
    return last && Date.now() - new Date(last.detectedAt).getTime() < OPEN_ALERT_MS ? last : null;
  });

  /** Synthèse affichée dans la carte « État de santé général » */
  protected readonly health = computed<{ level: HealthLevel; label: string; tone: BadgeTone }>(() => {
    if (this.stale()) {
      return { level: 'attention', label: 'Données anciennes', tone: 'pending' };
    }
    const alert = this.openAlert();
    if (alert?.severity === 'CRITICAL' || this.moveStatus().tone === 'critical') {
      return { level: 'critical', label: 'Critique', tone: 'critical' };
    }
    const latest = this.latest();
    if (alert || (latest && !this.isWithin(latest, this.thresholds()))) {
      return { level: 'attention', label: 'Attention', tone: 'high' };
    }
    return { level: 'stable', label: 'Stable', tone: 'normal' };
  });

  /** Phrase sous le statut général */
  protected readonly healthMessage = computed(() => {
    if (this.stale()) {
      return 'La montre n\'envoie plus de données : les valeurs affichées ne sont plus actuelles.';
    }
    const alert = this.openAlert();
    if (alert) {
      return `${ANOMALY_LABELS[alert.type]} : ${alert.details}`;
    }
    return this.health().level === 'stable'
      ? 'Toutes les constantes sont dans les seuils du patient.'
      : 'Au moins une constante est hors seuil sur la dernière mesure.';
  });

  /** Mini-courbes des cartes : 24 dernières mesures (environ 2 minutes avec le simulateur) */
  protected readonly trendHr = computed(() => this.heartRates().slice(-24));
  protected readonly trendSpo2 = computed(() => this.spo2Values().slice(-24));
  protected readonly trendTemp = computed(() => this.temperatures().slice(-24));
  protected readonly trendMove = computed(() => this.chronological().map((m) => m.acceleration).slice(-24));

  /** Anneau « dans les seuils » : circonférence d'un cercle de rayon 52 */
  protected readonly ringLength = 2 * Math.PI * 52;

  protected ago(date: string): string {
    return timeAgo(date, this.now());
  }

  protected retry(): void {
    this.reload$.next();
  }

  /** Télécharge les mesures de la dernière heure au format CSV (ouvrable dans Excel) */
  protected exportCsv(): void {
    const header = 'Horodatage;Pouls (bpm);SpO2 (%);Température (°C);Accélération (g);Chute;Latitude;Longitude';
    const rows = this.chronological().map((m) => [
      new Date(m.timestamp).toLocaleString('fr-FR'), m.heartRate ?? '', m.spo2 ?? '',
      m.temperature != null ? this.fr(m.temperature) : '', m.acceleration != null ? this.fr(m.acceleration) : '',
      m.fallDetected ? 'oui' : 'non', m.latitude ?? '', m.longitude ?? '',
    ].join(';'));
    const blob = new Blob(['﻿' + [header, ...rows].join('\n')], { type: 'text/csv;charset=utf-8' });
    const link = document.createElement('a');
    link.href = URL.createObjectURL(blob);
    link.download = `najda-patient-${this.patientId()}-mesures.csv`;
    link.click();
    URL.revokeObjectURL(link.href);
  }

  protected isWithin(m: Measurement, t: ThresholdRequest): boolean {
    const { heartRate: hr, spo2, temperature: temp } = m;
    return (hr === null || (hr >= t.minHeartRate && hr <= t.maxHeartRate))
      && (spo2 === null || spo2 >= t.minSpo2)
      && (temp === null || (temp >= t.minTemperature && temp <= t.maxTemperature))
      && !m.fallDetected;
  }

  private status(value: number | null | undefined, abnormal: boolean): { tone: BadgeTone; label: string } {
    if (value == null) {
      return { tone: 'neutral', label: 'Aucune donnée' };
    }
    return abnormal ? { tone: 'critical', label: 'Hors seuil' } : { tone: 'normal', label: 'Normal' };
  }

  private fr(value: number): string {
    return value.toLocaleString('fr-FR');
  }
}
