import { Component, computed, inject, input, signal } from '@angular/core';
import { DatePipe, DecimalPipe } from '@angular/common';
import { RouterLink } from '@angular/router';
import { DomSanitizer } from '@angular/platform-browser';
import { toObservable, toSignal } from '@angular/core/rxjs-interop';
import { catchError, forkJoin, map, merge, Observable, of, startWith, Subject, switchMap, timer } from 'rxjs';
import { MatCardModule } from '@angular/material/card';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatSelectModule } from '@angular/material/select';
import { MatTooltipModule } from '@angular/material/tooltip';

import { IncidentApi } from '../data/incident.api';
import {
  AvailableAmbulance, canCancel, canClose, DispatchMission, Incident, LIFECYCLE, needsAmbulance, Priority,
  PRIORITY_LABELS, STATUS_LABELS, StatusHistory,
} from '../data/incident.models';
import { IncidentStatusChip } from '../components/incident-status';
import { NotificationApi } from '../../notifications/data/notification.api';
import { CHANNEL_ICONS, NajdaNotification, ROLE_LABELS } from '../../notifications/data/notification.models';
import { NotificationService } from '../../../core/services/notification.service';

interface IncidentView {
  incident: Incident;
  history: StatusHistory[];
  dispatch: DispatchMission | null;
  notifications: NajdaNotification[] | null;
  /** Ambulances proposées tant que l'incident n'en a pas */
  ambulances: AvailableAmbulance[];
}

type LoadResult = IncidentView | { error: 'notfound' | 'unreachable' };

/** Opérateur : suivi complet d'un incident (étapes, patient, ambulance, historique, notifications) */
@Component({
  selector: 'app-incident-detail',
  imports: [
    DatePipe, DecimalPipe, RouterLink, MatCardModule, MatButtonModule, MatIconModule, MatFormFieldModule,
    MatSelectModule, MatTooltipModule, IncidentStatusChip,
  ],
  templateUrl: './incident-detail.html',
  styleUrl: './incident-detail.scss',
})
export class IncidentDetail {
  private readonly api = inject(IncidentApi);
  private readonly notificationApi = inject(NotificationApi);
  private readonly notify = inject(NotificationService);
  private readonly sanitizer = inject(DomSanitizer);

  /** Paramètre :id de la route (withComponentInputBinding) */
  readonly id = input.required<string>();

  protected readonly statusLabels: Record<string, string> = STATUS_LABELS;
  protected readonly priorityLabels: Record<string, string> = PRIORITY_LABELS;
  protected readonly roleLabels: Record<string, string> = ROLE_LABELS;
  protected readonly channelIcons: Record<string, string> = CHANNEL_ICONS;
  protected readonly priorities = Object.keys(PRIORITY_LABELS) as Priority[];
  protected readonly steps = LIFECYCLE;
  protected readonly busy = signal(false);
  /** Ambulance choisie pour l'affectation manuelle */
  protected readonly selectedAmbulance = signal<number | null>(null);

  private readonly reload$ = new Subject<void>();

  /** Incident et données liées, rechargés toutes les 3 s et après chaque action */
  private readonly result = toSignal(
    toObservable(this.id).pipe(
      switchMap((id) => merge(timer(0, 3000), this.reload$.pipe(startWith(null))).pipe(
        switchMap(() => this.load(Number(id))),
      )),
    ),
  );

  protected readonly view = computed(() => {
    const r = this.result();
    return r && 'incident' in r ? r : null;
  });
  protected readonly error = computed(() => {
    const r = this.result();
    return r && 'error' in r ? r.error : null;
  });
  protected readonly incident = computed(() => this.view()?.incident ?? null);

  protected readonly cancellable = computed(() => !!this.incident() && canCancel(this.incident()!.status));
  protected readonly closable = computed(() => !!this.incident() && canClose(this.incident()!.status));
  protected readonly assignable = computed(() => !!this.incident() && needsAmbulance(this.incident()!.status));

  /** Index de l'étape courante dans la frise (WAITING_AMBULANCE reste sur « Ouvert ») */
  protected readonly currentStep = computed(() => {
    const status = this.incident()?.status;
    if (!status || status === 'CANCELLED') {
      return -1;
    }
    return status === 'WAITING_AMBULANCE' ? 0 : LIFECYCLE.indexOf(status);
  });

  /** Carte OpenStreetMap centrée sur le patient (texte stable pour ne pas recharger l'iframe à chaque mise à jour) */
  private readonly mapUrl = computed(() => {
    const i = this.incident();
    if (!i || i.latitude === null || i.longitude === null) {
      return null;
    }
    const d = 0.01;
    const bbox = [i.longitude - d, i.latitude - d, i.longitude + d, i.latitude + d].map((v) => v.toFixed(5)).join(',');
    return `https://www.openstreetmap.org/export/embed.html?bbox=${bbox}&layer=mapnik&marker=${i.latitude},${i.longitude}`;
  });
  protected readonly safeMapUrl = computed(() => {
    const url = this.mapUrl();
    return url ? this.sanitizer.bypassSecurityTrustResourceUrl(url) : null;
  });

  /** Historique du plus récent au plus ancien */
  protected readonly history = computed(() => [...(this.view()?.history ?? [])].reverse());

  protected changePriority(priority: Priority): void {
    const incident = this.incident();
    if (!incident || priority === incident.priority) {
      return;
    }
    this.run(this.api.changePriority(incident.id, priority), `Priorité passée à « ${PRIORITY_LABELS[priority]} »`);
  }

  protected cancel(): void {
    const incident = this.incident();
    if (!incident) {
      return;
    }
    const reason = prompt('Motif de l\'annulation :', 'Fausse alerte confirmée par l\'opérateur');
    if (reason === null) {
      return;
    }
    this.run(this.api.cancel(incident.id, reason), 'Incident annulé');
  }

  protected close(): void {
    const incident = this.incident();
    if (!incident || !confirm(`Clôturer l'incident n°${incident.id} ?`)) {
      return;
    }
    this.run(this.api.close(incident.id, 'Intervention terminée'), 'Incident clôturé');
  }

  protected assign(): void {
    const incident = this.incident();
    const ambulanceId = this.selectedAmbulance();
    if (!incident || ambulanceId === null) {
      return;
    }
    this.busy.set(true);
    this.api.assignAmbulance(incident, ambulanceId).subscribe({
      next: () => {
        this.notify.success('Ambulance affectée : la mission est envoyée à l\'équipe');
        this.selectedAmbulance.set(null);
        this.busy.set(false);
        this.reload$.next();
      },
      error: (err) => {
        this.notify.error(err, 'Impossible d\'affecter cette ambulance');
        this.busy.set(false);
        this.reload$.next();
      },
    });
  }

  protected stepState(index: number): 'done' | 'current' | 'todo' {
    const current = this.currentStep();
    if (current < 0 || index > current) {
      return 'todo';
    }
    return index === current ? 'current' : 'done';
  }

  private run(action: Observable<Incident>, message: string): void {
    this.busy.set(true);
    action.subscribe({
      next: () => {
        this.notify.success(message);
        this.busy.set(false);
        this.reload$.next();
      },
      error: (err) => {
        this.notify.error(err);
        this.busy.set(false);
        this.reload$.next();
      },
    });
  }

  private load(id: number): Observable<LoadResult> {
    return this.api.getIncident(id).pipe(
      switchMap((incident) => forkJoin({
        incident: of(incident),
        history: this.api.getHistory(id).pipe(catchError(() => of([] as StatusHistory[]))),
        dispatch: this.api.getDispatch(incident.patientId, id).pipe(catchError(() => of(null))),
        notifications: this.notificationApi.byIncident(id).pipe(catchError(() => of(null))),
        ambulances: needsAmbulance(incident.status)
          ? this.api.getAvailableAmbulances().pipe(catchError(() => of([] as AvailableAmbulance[])))
          : of([] as AvailableAmbulance[]),
      })),
      map((view): LoadResult => view),
      catchError((err) => of<LoadResult>({ error: err?.status === 404 ? 'notfound' : 'unreachable' })),
    );
  }
}
