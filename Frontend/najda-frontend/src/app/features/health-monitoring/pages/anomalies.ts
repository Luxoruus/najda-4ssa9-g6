import { Component, computed, inject, signal } from '@angular/core';
import { DatePipe, DecimalPipe } from '@angular/common';
import { toObservable, toSignal } from '@angular/core/rxjs-interop';
import { catchError, combineLatest, of, switchMap, timer } from 'rxjs';
import { MatCardModule } from '@angular/material/card';
import { MatTableModule } from '@angular/material/table';
import { MatIconModule } from '@angular/material/icon';
import { MatSlideToggleModule } from '@angular/material/slide-toggle';
import { MatTooltipModule } from '@angular/material/tooltip';

import { HealthMonitoringApi } from '../data/health-monitoring.api';
import { Anomaly, ANOMALY_LABELS, SEVERITY_LABELS } from '../data/health-monitoring.models';
import { PatientContextService } from '../../../core/services/patient-context.service';

/** Historique des anomalies détectées (chutes, signes vitaux, SOS) */
@Component({
  selector: 'app-anomalies',
  imports: [DatePipe, DecimalPipe, MatCardModule, MatTableModule, MatIconModule, MatSlideToggleModule, MatTooltipModule],
  template: `
    <div class="page">
      <div class="page-header">
        <div>
          <h1>Alertes détectées</h1>
          <p>Chutes, signes vitaux anormaux et SOS · mise à jour toutes les 5 secondes</p>
        </div>
        <mat-slide-toggle [checked]="allPatients()" (change)="allPatients.set($event.checked)">
          Tous les patients
        </mat-slide-toggle>
      </div>

      <mat-card appearance="outlined">
        @if (anomalies() === null) {
          <p class="empty-state">Le service Health Monitoring est injoignable.</p>
        } @else {
          <table mat-table [dataSource]="anomalies() ?? []">
            <ng-container matColumnDef="detectedAt">
              <th mat-header-cell *matHeaderCellDef>Date</th>
              <td mat-cell *matCellDef="let a">{{ a.detectedAt | date: 'dd/MM/yyyy HH:mm:ss' }}</td>
            </ng-container>
            <ng-container matColumnDef="patient">
              <th mat-header-cell *matHeaderCellDef>Patient</th>
              <td mat-cell *matCellDef="let a">n°{{ a.patientId }}</td>
            </ng-container>
            <ng-container matColumnDef="type">
              <th mat-header-cell *matHeaderCellDef>Type</th>
              <td mat-cell *matCellDef="let a">
                <span class="type"><mat-icon>{{ icon(a) }}</mat-icon>{{ anomalyLabels[a.type] }}</span>
              </td>
            </ng-container>
            <ng-container matColumnDef="severity">
              <th mat-header-cell *matHeaderCellDef>Gravité</th>
              <td mat-cell *matCellDef="let a"><span class="severity" [class]="a.severity">{{ severityLabels[a.severity] }}</span></td>
            </ng-container>
            <ng-container matColumnDef="details">
              <th mat-header-cell *matHeaderCellDef>Détails</th>
              <td mat-cell *matCellDef="let a">{{ a.details }}</td>
            </ng-container>
            <ng-container matColumnDef="position">
              <th mat-header-cell *matHeaderCellDef>Position</th>
              <td mat-cell *matCellDef="let a">
                @if (a.latitude !== null) {
                  {{ a.latitude | number: '1.4-4' }}, {{ a.longitude | number: '1.4-4' }}
                } @else { — }
              </td>
            </ng-container>
            <ng-container matColumnDef="status">
              <th mat-header-cell *matHeaderCellDef>Transmise</th>
              <td mat-cell *matCellDef="let a">
                @if (a.publishStatus === 'PUBLISHED') {
                  <mat-icon class="ok" matTooltip="Événement envoyé au service Incident">check_circle</mat-icon>
                } @else {
                  <mat-icon class="pending" matTooltip="En attente : RabbitMQ indisponible">schedule</mat-icon>
                }
              </td>
            </ng-container>

            <tr mat-header-row *matHeaderRowDef="columns()"></tr>
            <tr mat-row *matRowDef="let row; columns: columns()"></tr>
            <tr class="mat-row" *matNoDataRow>
              <td class="empty-state" [attr.colspan]="columns().length">Aucune alerte</td>
            </tr>
          </table>
        }
      </mat-card>
    </div>
  `,
  styles: `
    .type { display: inline-flex; align-items: center; gap: 6px; }
    .type mat-icon { font-size: 20px; width: 20px; height: 20px; }
    .ok { color: var(--najda-ok); }
    .pending { color: var(--najda-warning); }
  `,
})
export class Anomalies {
  private readonly api = inject(HealthMonitoringApi);
  private readonly patientId = inject(PatientContextService).patientId;
  protected readonly anomalyLabels: Record<string, string> = ANOMALY_LABELS;
  protected readonly severityLabels: Record<string, string> = SEVERITY_LABELS;
  protected readonly allPatients = signal(false);

  protected readonly columns = computed(() => [
    'detectedAt', ...(this.allPatients() ? ['patient'] : []), 'type', 'severity', 'details', 'position', 'status',
  ]);

  protected readonly anomalies = toSignal(
    combineLatest([toObservable(this.patientId), toObservable(this.allPatients), timer(0, 5000)]).pipe(
      switchMap(([patientId, all]) =>
        this.api.getAnomalies(all ? undefined : patientId).pipe(catchError(() => of(null)))),
    ),
  );

  protected icon(a: Anomaly): string {
    return a.type === 'FALL' ? 'personal_injury' : a.type === 'SOS' ? 'sos' : 'monitor_heart';
  }
}
