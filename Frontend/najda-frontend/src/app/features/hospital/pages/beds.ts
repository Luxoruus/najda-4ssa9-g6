import { Component, computed, inject, Signal, signal } from '@angular/core';
import { HttpErrorResponse } from '@angular/common/http';
import { takeUntilDestroyed, toObservable, toSignal } from '@angular/core/rxjs-interop';
import { catchError, filter, map, merge, Observable, of, startWith, Subject, switchMap, timeout, timer } from 'rxjs';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatSelectModule } from '@angular/material/select';

import { HospitalApi } from '../data/hospital.api';
import { BedAvailability, Hospital, occupancyLevel, occupancyRate } from '../data/hospital.models';
import { NotificationService } from '../../../core/services/notification.service';
import { PageHeader } from '../../../shared/ui/page-header';
import { StatePanel } from '../../../shared/ui/state-panel';

const REFRESH_MS = 10_000;
/** Au-delà, le service est considéré comme injoignable (inférieur à la période de rafraîchissement) */
const TIMEOUT_MS = 8_000;

/** Résultat d'un chargement ; undefined tant qu'aucune réponse n'est arrivée */
interface Loaded<T> {
  items: T[];
  error: string | null;
}

/** Hôpital : lits libres par spécialité, modifiables par l'établissement */
@Component({
  selector: 'app-beds',
  imports: [MatButtonModule, MatIconModule, MatFormFieldModule, MatSelectModule, PageHeader, StatePanel],
  templateUrl: './beds.html',
  styleUrl: './beds.scss',
})
export class Beds {
  private readonly api = inject(HospitalApi);
  private readonly notify = inject(NotificationService);

  private readonly hospitalsReload$ = new Subject<void>();
  private readonly bedsReload$ = new Subject<void>();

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

  private readonly bedsState = signal<Loaded<BedAvailability> | undefined>(undefined);

  protected readonly beds = computed(() => (this.bedsState()?.items ?? []).map((bed) => {
    const rate = occupancyRate(bed);
    return { ...bed, rate, level: occupancyLevel(rate) };
  }));

  protected readonly error = computed(() => this.hospitalsState()?.error ?? this.bedsState()?.error ?? null);
  protected readonly noHospital = computed(() => {
    const state = this.hospitalsState();
    return !!state && !state.error && state.items.length === 0;
  });
  protected readonly loading = computed(() => !this.error() && !this.noHospital() && !this.bedsState());

  protected readonly kpis = computed(() => {
    const available = this.beds().reduce((sum, b) => sum + b.availableBeds, 0);
    const total = this.beds().reduce((sum, b) => sum + b.totalBeds, 0);
    return { available, occupied: total - available, full: this.beds().filter((b) => b.availableBeds === 0).length };
  });

  /** Lignes dont la mise à jour est en cours (boutons désactivés) */
  protected readonly updating = signal<ReadonlySet<number>>(new Set());

  constructor() {
    // Lits rechargés toutes les 10 s, et immédiatement après un changement d'hôpital ou une modification
    toObservable(this.hospitalId).pipe(
      switchMap((id) => id === null
        ? of(undefined)
        : merge(timer(0, REFRESH_MS), this.bedsReload$).pipe(
          switchMap(() => this.load(this.api.listBeds(id))),
          startWith(undefined),
        )),
      takeUntilDestroyed(),
    ).subscribe((state) => this.bedsState.set(state));
  }

  protected selectHospital(id: number): void {
    this.selectedId.set(id);
  }

  protected retry(): void {
    if (this.hospitals().length === 0) {
      this.hospitalsReload$.next();
    } else {
      this.bedsReload$.next();
    }
  }

  /** Le nombre de lits libres reste entre 0 et le total */
  protected canChange(bed: BedAvailability, delta: number): boolean {
    const next = bed.availableBeds + delta;
    return !this.updating().has(bed.id) && next >= 0 && next <= bed.totalBeds;
  }

  protected change(bed: BedAvailability, delta: number): void {
    if (!this.canChange(bed, delta)) return;
    this.setUpdating(bed.id, true);
    this.api.updateBeds(bed.hospitalId, {
      specialtyCode: bed.specialtyCode,
      availableBeds: bed.availableBeds + delta,
    }).pipe(timeout(TIMEOUT_MS)).subscribe({
      next: (updated) => {
        // valeur à jour affichée avant de réactiver les boutons : un second clic part du bon nombre
        this.bedsState.update((state) => state && {
          ...state, items: state.items.map((b) => b.id === updated.id ? updated : b),
        });
        this.setUpdating(bed.id, false);
        this.notify.success(`${updated.specialtyName} : ${updated.availableBeds} / ${updated.totalBeds} lits libres`);
        this.bedsReload$.next();
      },
      error: (err) => {
        this.notify.error(null, this.describe(err));
        this.setUpdating(bed.id, false);
        this.bedsReload$.next();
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
