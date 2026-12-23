import { Component, computed, inject, Signal, signal } from '@angular/core';
import { HttpErrorResponse } from '@angular/common/http';
import { toObservable, toSignal } from '@angular/core/rxjs-interop';
import { catchError, filter, map, merge, Observable, of, startWith, Subject, switchMap, timeout, timer } from 'rxjs';
import { MatTableModule } from '@angular/material/table';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatSelectModule } from '@angular/material/select';
import { MatDialog } from '@angular/material/dialog';

import { HospitalApi } from '../data/hospital.api';
import {
  ARRIVAL_STATUS_LABELS, ArrivalStatus, EmergencyArrival, Hospital, isPendingArrival, NEXT_ARRIVAL_ACTION,
} from '../data/hospital.models';
import { ArrivalStatusBadge } from '../components/arrival-status-badge';
import { NotificationService } from '../../../core/services/notification.service';
import { PageHeader } from '../../../shared/ui/page-header';
import { StatePanel } from '../../../shared/ui/state-panel';
import { ConfirmData, ConfirmDialog } from '../../../shared/ui/confirm-dialog';

const REFRESH_MS = 10_000;
/** Au-delà, le service est considéré comme injoignable (inférieur à la période de rafraîchissement) */
const TIMEOUT_MS = 8_000;

/** Résultat d'un chargement ; undefined tant qu'aucune réponse n'est arrivée */
interface Loaded<T> {
  items: T[];
  error: string | null;
}

/** Hôpital : tableau des patients attendus, avec suivi de leur statut */
@Component({
  selector: 'app-arrivals',
  imports: [
    MatTableModule, MatButtonModule, MatIconModule, MatFormFieldModule, MatSelectModule,
    PageHeader, StatePanel, ArrivalStatusBadge,
  ],
  templateUrl: './arrivals.html',
  styleUrl: './arrivals.scss',
})
export class Arrivals {
  private readonly api = inject(HospitalApi);
  private readonly dialog = inject(MatDialog);
  private readonly notify = inject(NotificationService);

  protected readonly columns = [
    'patient', 'incident', 'ambulance', 'eta', 'status', 'vitals', 'suspicion', 'actions',
  ];

  private readonly hospitalsReload$ = new Subject<void>();
  private readonly arrivalsReload$ = new Subject<void>();

  /** Liste des hôpitaux : nouvel essai automatique tant qu'elle n'a pas pu être chargée */
  private readonly hospitalsState: Signal<Loaded<Hospital> | undefined> = toSignal(
    merge(
      timer(0, REFRESH_MS).pipe(filter(() => this.hospitals().length === 0)),
      this.hospitalsReload$,
    ).pipe(switchMap(() => this.load(this.api.listHospitals()))),
  );
  protected readonly hospitals = computed(() => this.hospitalsState()?.items ?? []);

  /** Choix de l'utilisateur ; à défaut, le premier hôpital de la liste */
  private readonly selectedId = signal<number | null>(null);
  protected readonly hospitalId = computed(() => this.selectedId() ?? this.hospitals()[0]?.id ?? null);

  /** Arrivées rechargées toutes les 10 s, et immédiatement après un changement d'hôpital ou de statut */
  private readonly arrivalsState = toSignal(
    toObservable(this.hospitalId).pipe(
      switchMap((id) => id === null
        ? of(undefined)
        : merge(timer(0, REFRESH_MS), this.arrivalsReload$).pipe(
          switchMap(() => this.load(this.api.listArrivals(id))),
          startWith(undefined),
        )),
    ),
  );
  protected readonly arrivals = computed(() => this.arrivalsState()?.items ?? []);

  protected readonly error = computed(() => this.hospitalsState()?.error ?? this.arrivalsState()?.error ?? null);
  protected readonly noHospital = computed(() => {
    const state = this.hospitalsState();
    return !!state && !state.error && state.items.length === 0;
  });
  protected readonly loading = computed(() => !this.error() && !this.noHospital() && !this.arrivalsState());

  protected readonly kpis = computed(() => {
    const count = (status: ArrivalStatus) => this.arrivals().filter((a) => a.status === status).length;
    return { announced: count('ANNOUNCED'), enRoute: count('EN_ROUTE'), arrived: count('ARRIVED') };
  });

  /** Arrivées dont le changement de statut est en cours (boutons désactivés) */
  protected readonly updating = signal<ReadonlySet<number>>(new Set());

  protected readonly trackById = (_: number, arrival: EmergencyArrival): number => arrival.id;

  protected selectHospital(id: number): void {
    this.selectedId.set(id);
  }

  protected retry(): void {
    if (this.hospitals().length === 0) {
      this.hospitalsReload$.next();
    } else {
      this.arrivalsReload$.next();
    }
  }

  protected nextAction(arrival: EmergencyArrival) {
    return NEXT_ARRIVAL_ACTION[arrival.status];
  }

  protected isPending(arrival: EmergencyArrival): boolean {
    return isPendingArrival(arrival.status);
  }

  protected cancel(arrival: EmergencyArrival): void {
    this.dialog.open<ConfirmDialog, ConfirmData, boolean>(ConfirmDialog, {
      width: '420px',
      data: {
        title: `Annuler l'arrivée du patient #${arrival.patientId} ?`,
        message: `L'arrivée liée à l'incident #${arrival.incidentId} ne sera plus attendue par l'hôpital.`,
        confirmLabel: 'Confirmer l\'annulation',
      },
    }).afterClosed().pipe(filter(Boolean)).subscribe(() => this.changeStatus(arrival, 'CANCELLED'));
  }

  protected changeStatus(arrival: EmergencyArrival, status: ArrivalStatus): void {
    this.setUpdating(arrival.id, true);
    this.api.updateArrivalStatus(arrival.hospitalId, arrival.id, status).subscribe({
      next: () => {
        this.notify.success(`Patient #${arrival.patientId} : ${ARRIVAL_STATUS_LABELS[status]}`);
        this.setUpdating(arrival.id, false);
        this.arrivalsReload$.next();
      },
      error: (err) => {
        this.notify.error(null, this.describe(err));
        this.setUpdating(arrival.id, false);
        this.arrivalsReload$.next();
      },
    });
  }

  private setUpdating(id: number, active: boolean): void {
    this.updating.update((current) => {
      const next = new Set(current);
      if (active) {
        next.add(id);
      } else {
        next.delete(id);
      }
      return next;
    });
  }

  private load<T>(request: Observable<T[]>): Observable<Loaded<T>> {
    return request.pipe(
      timeout(TIMEOUT_MS),
      map((items): Loaded<T> => ({ items, error: null })),
      catchError((err) => of<Loaded<T>>({ items: [], error: this.describe(err) })),
    );
  }

  /** Le Hospital Service renvoie ses erreurs dans le champ « message » */
  private describe(error: unknown): string {
    if (error instanceof HttpErrorResponse) {
      if (error.status === 401 || error.status === 403) {
        return 'Votre compte n\'est pas autorisé à effectuer cette opération.';
      }
      const message = (error.error as { message?: unknown } | null)?.message;
      if ([400, 404, 409].includes(error.status) && typeof message === 'string' && message) {
        return message;
      }
    }
    return 'Le service hospitalier ne répond pas. Vérifiez qu\'il est démarré, puis réessayez.';
  }
}
