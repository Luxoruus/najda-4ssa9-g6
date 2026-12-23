import { Component, computed, inject, Signal, signal } from '@angular/core';
import { HttpErrorResponse } from '@angular/common/http';
import { takeUntilDestroyed, toObservable, toSignal } from '@angular/core/rxjs-interop';
import { catchError, filter, map, merge, Observable, of, startWith, Subject, switchMap, timeout, timer } from 'rxjs';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatSelectModule } from '@angular/material/select';

import { HospitalApi } from '../data/hospital.api';
import { Equipment, EQUIPMENT_STATUS_LABELS, EquipmentStatus, Hospital } from '../data/hospital.models';
import { EquipmentStatusBadge } from '../components/equipment-status-badge';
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

/** Hôpital : équipements médicaux et leur statut, modifiable par l'établissement */
@Component({
  selector: 'app-equipment',
  imports: [
    MatButtonModule, MatIconModule, MatFormFieldModule, MatSelectModule, PageHeader, StatePanel, EquipmentStatusBadge,
  ],
  templateUrl: './equipment.html',
  styleUrl: './equipment.scss',
})
export class EquipmentPage {
  private readonly api = inject(HospitalApi);
  private readonly notify = inject(NotificationService);

  protected readonly statusLabels = EQUIPMENT_STATUS_LABELS;
  private readonly statuses = Object.keys(EQUIPMENT_STATUS_LABELS) as EquipmentStatus[];

  private readonly hospitalsReload$ = new Subject<void>();
  private readonly equipmentReload$ = new Subject<void>();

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

  private readonly equipmentState = signal<Loaded<Equipment> | undefined>(undefined);

  protected readonly equipment = computed(() => this.equipmentState()?.items ?? []);

  protected readonly error = computed(() => this.hospitalsState()?.error ?? this.equipmentState()?.error ?? null);
  protected readonly noHospital = computed(() => {
    const state = this.hospitalsState();
    return !!state && !state.error && state.items.length === 0;
  });
  protected readonly loading = computed(() => !this.error() && !this.noHospital() && !this.equipmentState());

  protected readonly kpis = computed(() => {
    const count = (status: EquipmentStatus) => this.equipment().filter((e) => e.status === status).length;
    return { available: count('AVAILABLE'), inUse: count('IN_USE'), outOfService: count('OUT_OF_SERVICE') };
  });

  /** Équipements dont la mise à jour est en cours (boutons désactivés) */
  protected readonly updating = signal<ReadonlySet<number>>(new Set());

  constructor() {
    // Équipements rechargés toutes les 10 s, et immédiatement après un changement d'hôpital ou une modification
    toObservable(this.hospitalId).pipe(
      switchMap((id) => id === null
        ? of(undefined)
        : merge(timer(0, REFRESH_MS), this.equipmentReload$).pipe(
          switchMap(() => this.load(this.api.listEquipment(id))),
          startWith(undefined),
        )),
      takeUntilDestroyed(),
    ).subscribe((state) => this.equipmentState.set(state));
  }

  protected selectHospital(id: number): void {
    this.selectedId.set(id);
  }

  protected retry(): void {
    if (this.hospitals().length === 0) {
      this.hospitalsReload$.next();
    } else {
      this.equipmentReload$.next();
    }
  }

  /** Statuts proposés : tous sauf le statut actuel */
  protected otherStatuses(equipment: Equipment): EquipmentStatus[] {
    return this.statuses.filter((status) => status !== equipment.status);
  }

  /** Le nom est facultatif côté service : à défaut, on affiche le type */
  protected displayName(equipment: Equipment): string {
    return equipment.name || equipment.type;
  }

  protected changeStatus(equipment: Equipment, status: EquipmentStatus): void {
    if (this.updating().has(equipment.id)) return;
    this.setUpdating(equipment.id, true);
    this.api.updateEquipmentStatus(equipment.hospitalId, equipment.id, status).pipe(timeout(TIMEOUT_MS)).subscribe({
      next: (updated) => {
        // valeur à jour affichée avant de réactiver les boutons
        this.equipmentState.update((state) => state && {
          ...state, items: state.items.map((e) => e.id === updated.id ? updated : e),
        });
        this.setUpdating(equipment.id, false);
        this.notify.success(`${this.displayName(updated)} : ${EQUIPMENT_STATUS_LABELS[updated.status]}`);
        this.equipmentReload$.next();
      },
      error: (err) => {
        this.notify.error(null, this.describe(err));
        this.setUpdating(equipment.id, false);
        this.equipmentReload$.next();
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
