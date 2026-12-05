import { Component, computed, effect, inject, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { toObservable, toSignal } from '@angular/core/rxjs-interop';
import { catchError, of, switchMap } from 'rxjs';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';

import { HealthMonitoringApi } from '../data/health-monitoring.api';
import { Anomaly } from '../data/health-monitoring.models';
import { PatientContextService } from '../../../core/services/patient-context.service';
import { NotificationService } from '../../../core/services/notification.service';

/**
 * Espace personne âgée : un seul grand bouton SOS, lisible et facile à toucher.
 * L'alerte part depuis la montre active du patient.
 */
@Component({
  selector: 'app-sos',
  imports: [DatePipe, MatButtonModule, MatIconModule],
  template: `
    <div class="sos-page">
      @if (sent(); as alert) {
        <div class="confirmation">
          <mat-icon class="big ok">check_circle</mat-icon>
          <h1>Alerte envoyée</h1>
          <p>Les secours et votre famille sont prévenus.<br>Restez calme, de l'aide arrive.</p>
          <p class="time">Envoyée à {{ alert.detectedAt | date: 'HH:mm:ss' }}</p>
          <button mat-stroked-button (click)="sent.set(null)">Retour</button>
        </div>
      } @else {
        <h1>Besoin d'aide ?</h1>
        <p class="subtitle">Appuyez sur le bouton pour prévenir les secours</p>

        <button class="sos-button" [disabled]="!device() || sending()" (click)="send()">
          <span class="sos-label">SOS</span>
          <span class="sos-hint">{{ sending() ? 'Envoi…' : 'Appuyer ici' }}</span>
        </button>

        @if (devicesLoaded() && !device()) {
          <p class="warning">
            <mat-icon>watch_off</mat-icon>
            Aucune montre active pour le patient n°{{ patientId() }}.
          </p>
        } @else if (device(); as d) {
          <p class="device">Montre : {{ d.serialNumber }}</p>
        }
      }
    </div>
  `,
  styles: `
    .sos-page {
      display: flex; flex-direction: column; align-items: center; justify-content: center;
      min-height: calc(100vh - 64px); padding: 24px; text-align: center;
    }
    h1 { font-size: 32px; font-weight: 500; margin: 0 0 8px; }
    .subtitle { font-size: 18px; color: var(--najda-muted); margin: 0 0 32px; }
    .sos-button {
      width: 240px; height: 240px; border-radius: 50%; border: none; cursor: pointer;
      background: radial-gradient(circle at 35% 30%, #ef5350, #b71c1c);
      color: #fff; box-shadow: 0 12px 30px rgba(183, 28, 28, 0.45), 0 0 0 12px rgba(239, 83, 80, 0.18);
      display: flex; flex-direction: column; align-items: center; justify-content: center;
      transition: transform 0.1s;
    }
    .sos-button:active:not(:disabled) { transform: scale(0.96); }
    .sos-button:disabled { background: #bdbdbd; box-shadow: none; cursor: not-allowed; }
    .sos-label { font-size: 64px; font-weight: 700; letter-spacing: 4px; }
    .sos-hint { font-size: 16px; opacity: 0.9; }
    .device { margin-top: 28px; color: var(--najda-muted); }
    .warning { display: flex; align-items: center; gap: 8px; margin-top: 28px; color: var(--najda-danger); }
    .confirmation p { font-size: 18px; margin: 8px 0; }
    .confirmation .time { color: var(--najda-muted); font-size: 14px; }
    .confirmation button { margin-top: 24px; }
    .big { font-size: 96px; width: 96px; height: 96px; }
    .ok { color: var(--najda-ok); }
  `,
})
export class Sos {
  private readonly api = inject(HealthMonitoringApi);
  private readonly notify = inject(NotificationService);
  protected readonly patientId = inject(PatientContextService).patientId;

  protected readonly sending = signal(false);
  protected readonly sent = signal<Anomaly | null>(null);

  private readonly devices = toSignal(
    toObservable(this.patientId).pipe(
      switchMap((id) => this.api.getDevices(id).pipe(catchError(() => of([])))),
    ),
  );
  protected readonly devicesLoaded = computed(() => this.devices() !== undefined);
  protected readonly device = computed(() => (this.devices() ?? []).find((d) => d.active) ?? null);

  constructor() {
    // un autre patient sélectionné : on revient à l'écran du bouton
    effect(() => {
      this.patientId();
      this.sent.set(null);
    });
  }

  protected send(): void {
    const device = this.device();
    if (!device) {
      return;
    }
    this.sending.set(true);
    this.api.triggerSos(device.id).subscribe({
      next: (anomaly) => {
        this.sent.set(anomaly);
        this.sending.set(false);
      },
      error: (err) => {
        this.notify.error(err, 'L\'alerte n\'a pas pu être envoyée');
        this.sending.set(false);
      },
    });
  }
}
