import { Component, inject } from '@angular/core';
import { DatePipe, DecimalPipe } from '@angular/common';
import { toSignal } from '@angular/core/rxjs-interop';
import { catchError, map, of } from 'rxjs';
import { MAT_DIALOG_DATA, MatDialogModule } from '@angular/material/dialog';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';

import { HealthMonitoringApi } from '../data/health-monitoring.api';
import { Anomaly, ANOMALY_ICONS, ANOMALY_LABELS, AnomalyType, Measurement } from '../data/health-monitoring.models';
import { SeverityBadge, TransmissionBadge } from '../../../shared/ui/badge';

/** Clés de routage RabbitMQ utilisées par EventPublisher (exchange monitoring.events) */
const ROUTING_KEYS: Record<AnomalyType, string> = {
  FALL: 'monitoring.fall.detected',
  VITAL_SIGN: 'monitoring.vitals.abnormal',
  SOS: 'monitoring.sos.triggered',
};

/** Panneau latéral : détail complet d'une alerte */
@Component({
  selector: 'app-alert-detail',
  imports: [DatePipe, DecimalPipe, MatDialogModule, MatButtonModule, MatIconModule, SeverityBadge, TransmissionBadge],
  template: `
    <div class="panel">
      <header>
        <span class="icon-chip big" [class]="a.severity === 'CRITICAL' ? 'critical' : 'high'">
          <mat-icon>{{ icons[a.type] }}</mat-icon>
        </span>
        <div class="head-text">
          <h2>{{ labels[a.type] }}</h2>
          <p>{{ a.detectedAt | date: "EEEE d MMMM yyyy 'à' HH:mm:ss" }}</p>
        </div>
        <button mat-icon-button mat-dialog-close aria-label="Fermer"><mat-icon>close</mat-icon></button>
      </header>
      <div class="badges">
        <app-severity-badge [severity]="a.severity" />
        <app-transmission-badge [status]="a.publishStatus" />
      </div>

      <section>
        <h3>Détails</h3>
        <p class="details">{{ a.details }}</p>
        <dl>
          <dt>Patient</dt><dd>Patient #{{ a.patientId }}</dd>
          <dt>Appareil</dt><dd>{{ deviceSerial() ?? a.deviceId }}</dd>
          <dt>Identifiant</dt><dd class="mono">{{ a.id }}</dd>
        </dl>
      </section>

      <section>
        <h3>Valeurs mesurées</h3>
        @if (a.measurementId === null) {
          <p class="muted">Alerte déclenchée manuellement : aucune mesure associée.</p>
        } @else if (measurement() === undefined) {
          <div class="skeleton sk"></div>
        } @else if (measurement(); as m) {
          <div class="vitals">
            <div class="vital hr"><span>Pouls</span><strong>{{ m.heartRate ?? '—' }} <small>bpm</small></strong></div>
            <div class="vital spo2"><span>SpO2</span><strong>{{ m.spo2 ?? '—' }} <small>%</small></strong></div>
            <div class="vital temp"><span>Température</span>
              <strong>{{ m.temperature != null ? (m.temperature | number: '1.1-1') : '—' }} <small>°C</small></strong></div>
            <div class="vital move"><span>Accélération</span>
              <strong>{{ m.acceleration != null ? (m.acceleration | number: '1.2-2') : '—' }} <small>g</small></strong></div>
          </div>
          <p class="muted small">Mesure du {{ m.timestamp | date: 'dd/MM/yyyy HH:mm:ss' }}</p>
        } @else {
          <p class="muted">La mesure d'origine n'est plus disponible (historique de 60 minutes).</p>
        }
      </section>

      <section>
        <h3>Position GPS</h3>
        @if (a.latitude !== null) {
          <div class="gps">
            <span class="icon-chip"><mat-icon>location_on</mat-icon></span>
            <span class="mono">{{ a.latitude | number: '1.5-5' }}, {{ a.longitude | number: '1.5-5' }}</span>
            <a mat-button target="_blank" rel="noopener"
               [href]="'https://www.openstreetmap.org/?mlat=' + a.latitude + '&mlon=' + a.longitude + '#map=17/' + a.latitude + '/' + a.longitude">
              Voir sur la carte <mat-icon iconPositionEnd>open_in_new</mat-icon>
            </a>
          </div>
        } @else {
          <p class="muted">Position non transmise par l'appareil.</p>
        }
      </section>

      <section>
        <h3>Historique de transmission</h3>
        <ol class="timeline">
          <li class="done">
            <strong>Anomalie détectée</strong>
            <span>{{ a.detectedAt | date: 'HH:mm:ss' }} · Health Monitoring Service</span>
          </li>
          @if (a.publishStatus === 'PUBLISHED') {
            <li class="done">
              <strong>Transmise à la plateforme d'urgence</strong>
              <span>Événement <code>{{ routingKey }}</code> envoyé au service Incident</span>
            </li>
          } @else {
            <li class="pending">
              <strong>Transmission en attente</strong>
              <span>Messagerie indisponible : nouvel essai automatique toutes les 30 secondes</span>
            </li>
          }
        </ol>
        <p class="muted small">La prise en charge (intervention, ambulance) est suivie par le service Incident.</p>
      </section>
    </div>
  `,
  styles: `
    .panel { padding: 24px; display: flex; flex-direction: column; gap: 22px; }
    header { display: flex; align-items: center; gap: 14px; }
    .big { width: 48px; height: 48px; border-radius: 14px; }
    .head-text { flex: 1; min-width: 0; }
    h2 { margin: 0; font-size: 20px; font-weight: 700; }
    header p { margin: 2px 0 0; color: var(--najda-muted); font-size: 13px; }
    header p::first-letter { text-transform: uppercase; }
    .badges { display: flex; gap: 8px; margin-top: -8px; }
    section { border-top: 1px solid var(--najda-divider); padding-top: 18px; }
    h3 { margin: 0 0 10px; font-size: 12px; font-weight: 600; text-transform: uppercase; letter-spacing: 0.6px; color: var(--najda-muted); }
    .details { margin: 0 0 12px; font-size: 15px; font-weight: 500; }
    dl { display: grid; grid-template-columns: 110px 1fr; gap: 8px; margin: 0; font-size: 13px; }
    dt { color: var(--najda-muted); }
    dd { margin: 0; overflow: hidden; text-overflow: ellipsis; }
    .mono { font-family: 'Roboto Mono', monospace; font-size: 12px; }
    .vitals { display: grid; grid-template-columns: 1fr 1fr; gap: 10px; }
    .vital { padding: 12px 14px; border-radius: 12px; display: flex; flex-direction: column; gap: 2px; }
    .vital span { font-size: 12px; color: var(--najda-muted); }
    .vital strong { font-size: 20px; font-weight: 700; }
    .vital small { font-size: 12px; font-weight: 500; color: var(--najda-muted); }
    .hr { background: var(--vital-hr-bg); } .spo2 { background: var(--vital-spo2-bg); }
    .temp { background: var(--vital-temp-bg); } .move { background: var(--vital-move-bg); }
    .small { font-size: 12px; margin: 8px 0 0; }
    .muted { color: var(--najda-muted); margin: 0; }
    .sk { height: 120px; }
    .gps { display: flex; align-items: center; gap: 10px; flex-wrap: wrap; }
    .gps a { color: var(--najda-coral-deep); }
    .timeline { list-style: none; margin: 0; padding: 0 0 0 18px; border-left: 2px solid var(--najda-border); }
    .timeline li { position: relative; padding: 0 0 16px 14px; display: flex; flex-direction: column; gap: 2px; }
    .timeline li::before {
      content: ''; position: absolute; left: -25px; top: 3px; width: 12px; height: 12px; border-radius: 50%;
      border: 2px solid #fff; box-shadow: 0 0 0 1px var(--najda-border);
    }
    .timeline .done::before { background: var(--st-normal); }
    .timeline .pending::before { background: var(--st-pending); }
    .timeline span { font-size: 12px; color: var(--najda-muted); }
    code { font-size: 11px; background: #f6f5f3; padding: 1px 5px; border-radius: 4px; }
  `,
})
export class AlertDetail {
  private readonly api = inject(HealthMonitoringApi);
  protected readonly a = inject<Anomaly>(MAT_DIALOG_DATA);
  protected readonly labels: Record<string, string> = ANOMALY_LABELS;
  protected readonly icons: Record<string, string> = ANOMALY_ICONS;
  protected readonly routingKey = ROUTING_KEYS[this.a.type];

  /** Numéro de série de l'appareil (ex. SIM-001) ; null si l'appareil n'est plus trouvé */
  protected readonly deviceSerial = toSignal(
    this.api.getDevices(this.a.patientId).pipe(
      map((devices) => devices.find((d) => d.id === this.a.deviceId)?.serialNumber ?? null),
      catchError(() => of(null)),
    ),
    { initialValue: null },
  );

  /** Mesure à l'origine de l'alerte (recherchée autour de l'heure de détection) ; null si introuvable */
  protected readonly measurement = toSignal(
    this.a.measurementId === null
      ? of(null)
      : this.api.getMeasurements(this.a.patientId, new Date(new Date(this.a.detectedAt).getTime() - 5 * 60_000)).pipe(
        map((list: Measurement[]) => list.find((m) => m.id === this.a.measurementId) ?? null),
        catchError(() => of(null)),
      ),
  );
}
