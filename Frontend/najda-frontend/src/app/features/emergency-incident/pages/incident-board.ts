import { Component, computed, inject, signal } from '@angular/core';
import { DatePipe, DecimalPipe } from '@angular/common';
import { Router, RouterLink } from '@angular/router';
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
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { MatTooltipModule } from '@angular/material/tooltip';

import { IncidentApi } from '../data/incident.api';
import {
  ACTIVE_STATUSES, Alert, DEFAULT_POSITION, Incident, Priority, PRIORITY_LABELS, SOURCE_ICONS, SOURCE_LABELS,
} from '../data/incident.models';
import { IncidentStatusChip } from '../components/incident-status';
import { PatientContextService } from '../../../core/services/patient-context.service';
import { NotificationService } from '../../../core/services/notification.service';

/** Opérateur : alertes en attente (compte à rebours de 30 s) et incidents en cours */
@Component({
  selector: 'app-incident-board',
  imports: [
    DatePipe, DecimalPipe, RouterLink, ReactiveFormsModule, MatCardModule, MatTableModule, MatButtonModule,
    MatIconModule, MatFormFieldModule, MatInputModule, MatSelectModule, MatSlideToggleModule, MatProgressBarModule,
    MatTooltipModule, IncidentStatusChip,
  ],
  templateUrl: './incident-board.html',
  styleUrl: './incident-board.scss',
})
export class IncidentBoard {
  private readonly api = inject(IncidentApi);
  private readonly notify = inject(NotificationService);
  private readonly router = inject(Router);
  private readonly patientContext = inject(PatientContextService);

  protected readonly priorityLabels: Record<string, string> = PRIORITY_LABELS;
  protected readonly sourceLabels: Record<string, string> = SOURCE_LABELS;
  protected readonly sourceIcons: Record<string, string> = SOURCE_ICONS;
  protected readonly priorities = Object.keys(PRIORITY_LABELS) as Priority[];
  protected readonly columns = ['id', 'patient', 'priority', 'status', 'ambulance', 'createdAt', 'open'];

  protected readonly showAll = signal(false);
  protected readonly showForm = signal(false);
  protected readonly saving = signal(false);
  /** Alerte sur laquelle une action est en cours (boutons désactivés) */
  protected readonly busyAlert = signal<number | null>(null);

  private readonly reload$ = new Subject<void>();

  /** Horloge à la seconde pour les comptes à rebours */
  protected readonly now = toSignal(timer(0, 1000).pipe(map(() => Date.now())), { initialValue: Date.now() });

  /** Alertes en attente et incidents, rechargés toutes les 3 s et après chaque action */
  private readonly data = toSignal(
    merge(this.reload$, timer(0, 3000)).pipe(
      switchMap(() => forkJoin({
        alerts: this.api.getAlerts('PENDING').pipe(catchError(() => of(null))),
        incidents: this.api.getIncidents().pipe(catchError(() => of(null))),
      })),
    ),
  );

  protected readonly unreachable = computed(() => this.data() !== undefined && this.data()?.incidents === null);

  protected readonly pendingAlerts = computed(() =>
    [...(this.data()?.alerts ?? [])].sort((a, b) => time(a.expiresAt) - time(b.expiresAt)));

  private readonly allIncidents = computed(() =>
    [...(this.data()?.incidents ?? [])].sort((a, b) => time(b.createdAt) - time(a.createdAt)));

  private readonly activeIncidents = computed(() =>
    this.allIncidents().filter((i) => ACTIVE_STATUSES.includes(i.status)));

  protected readonly incidents = computed(() => (this.showAll() ? this.allIncidents() : this.activeIncidents()));

  protected readonly stats = computed(() => {
    const active = this.activeIncidents();
    return {
      pending: this.pendingAlerts().length,
      active: active.length,
      waiting: active.filter((i) => i.status === 'OPEN' || i.status === 'WAITING_AMBULANCE').length,
      critical: active.filter((i) => i.priority === 'CRITICAL').length,
    };
  });

  protected readonly form = inject(FormBuilder).nonNullable.group({
    patientId: [this.patientContext.patientId(), [Validators.required, Validators.min(1)]],
    priority: ['HIGH' as Priority, Validators.required],
    reason: ['', [Validators.required, Validators.maxLength(500)]],
    latitude: [DEFAULT_POSITION.latitude, [Validators.min(-90), Validators.max(90)]],
    longitude: [DEFAULT_POSITION.longitude, [Validators.min(-180), Validators.max(180)]],
  });

  /** Secondes restantes avant la confirmation automatique de l'alerte */
  protected remaining(alert: Alert): number {
    return Math.max(0, Math.ceil((time(alert.expiresAt) - this.now()) / 1000));
  }

  /** Barre de progression : part du délai qui reste */
  protected progress(alert: Alert): number {
    const total = (time(alert.expiresAt) - time(alert.createdAt)) / 1000;
    return total > 0 ? (this.remaining(alert) / total) * 100 : 0;
  }

  /** Durée écoulée depuis la création, en minutes */
  protected minutesSince(incident: Incident): number {
    return Math.max(0, Math.floor((this.now() - time(incident.createdAt)) / 60000));
  }

  protected confirmAlert(alert: Alert): void {
    this.busyAlert.set(alert.id);
    this.api.confirmAlert(alert.id).subscribe({
      next: (a) => {
        this.notify.success(`Alerte confirmée : incident n°${a.incidentId} créé`);
        this.busyAlert.set(null);
        this.reload$.next();
      },
      error: (err) => {
        this.notify.error(err, 'Impossible de confirmer l\'alerte');
        this.busyAlert.set(null);
        this.reload$.next();
      },
    });
  }

  protected cancelAlert(alert: Alert): void {
    this.busyAlert.set(alert.id);
    this.api.cancelAlert(alert.id).subscribe({
      next: () => {
        this.notify.success('Fausse alerte annulée');
        this.busyAlert.set(null);
        this.reload$.next();
      },
      error: (err) => {
        this.notify.error(err, 'Impossible d\'annuler l\'alerte');
        this.busyAlert.set(null);
        this.reload$.next();
      },
    });
  }

  protected toggleForm(): void {
    this.showForm.update((v) => !v);
    this.form.controls.patientId.setValue(this.patientContext.patientId());
  }

  protected create(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    this.saving.set(true);
    this.api.createIncident(this.form.getRawValue()).subscribe({
      next: (incident) => {
        this.notify.success(`Incident n°${incident.id} créé`);
        this.saving.set(false);
        this.showForm.set(false);
        this.form.reset({ ...DEFAULT_POSITION, patientId: this.patientContext.patientId(), priority: 'HIGH', reason: '' });
        this.router.navigate(['/operateur/incidents', incident.id]);
      },
      error: (err) => {
        this.notify.error(err, 'Impossible de créer l\'incident');
        this.saving.set(false);
      },
    });
  }

  protected open(incident: Incident): void {
    this.router.navigate(['/operateur/incidents', incident.id]);
  }
}

function time(iso: string): number {
  return new Date(iso).getTime();
}
