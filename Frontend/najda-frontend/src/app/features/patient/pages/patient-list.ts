import { Component, computed, inject, input, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { toObservable, toSignal } from '@angular/core/rxjs-interop';
import { ActivatedRoute, Router } from '@angular/router';
import { catchError, debounceTime, distinctUntilChanged, filter, map, merge, of, startWith, Subject, switchMap } from 'rxjs';
import { MatTableModule } from '@angular/material/table';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatTooltipModule } from '@angular/material/tooltip';
import { MatDialog } from '@angular/material/dialog';

import { PatientApi } from '../data/patient.api';
import { ageOf, fullName, initialsOf, Patient } from '../data/patient.models';
import { PatientFormData, PatientFormDialog } from '../components/patient-form-dialog';
import { AuthService } from '../../../core/auth/auth.service';
import { NotificationService } from '../../../core/services/notification.service';
import { PageHeader } from '../../../shared/ui/page-header';
import { StatePanel } from '../../../shared/ui/state-panel';
import { ConfirmData, ConfirmDialog } from '../../../shared/ui/confirm-dialog';

interface ListState {
  patients: Patient[];
  unreachable: boolean;
}

/**
 * Liste des patients (Patient Service) : recherche par nom ou prénom, ouverture du dossier.
 * Administrateur : création et suppression. Opérateur : consultation seule (route data readOnly).
 */
@Component({
  selector: 'app-patient-list',
  imports: [
    DatePipe, MatTableModule, MatButtonModule, MatIconModule, MatFormFieldModule, MatInputModule, MatTooltipModule,
    PageHeader, StatePanel,
  ],
  templateUrl: './patient-list.html',
  styleUrl: './patient-list.scss',
})
export class PatientList {
  private readonly api = inject(PatientApi);
  private readonly notify = inject(NotificationService);
  private readonly dialog = inject(MatDialog);
  private readonly router = inject(Router);
  private readonly route = inject(ActivatedRoute);
  private readonly auth = inject(AuthService);

  /** Route data : consultation seule (espace opérateur) */
  readonly readOnly = input(false);
  protected readonly canEdit = computed(() => !this.readOnly() && this.auth.isAdmin);

  protected readonly columns = ['patient', 'age', 'telephone', 'adresse', 'actions'];
  protected readonly fullName = fullName;
  protected readonly initialsOf = initialsOf;
  protected readonly ageOf = ageOf;

  protected readonly query = signal('');
  private readonly reload$ = new Subject<void>();

  /** Liste complète, ou résultat de GET /api/patients/search?q= quand un texte est saisi */
  private readonly state = toSignal(
    merge(
      toObservable(this.query).pipe(debounceTime(250), map((q) => q.trim()), distinctUntilChanged()),
      this.reload$.pipe(map(() => this.query().trim())),
    ).pipe(
      switchMap((q) => (q ? this.api.search(q) : this.api.list()).pipe(
        map((patients): ListState => ({ patients, unreachable: false })),
        catchError(() => of<ListState>({ patients: [], unreachable: true })),
        startWith(undefined),
      )),
    ),
  );

  protected readonly loading = computed(() => this.state() === undefined);
  protected readonly unreachable = computed(() => this.state()?.unreachable ?? false);
  protected readonly patients = computed(() =>
    [...(this.state()?.patients ?? [])].sort((a, b) => a.nom.localeCompare(b.nom, 'fr')));
  protected readonly searching = computed(() => this.query().trim().length > 0);

  /** Chiffres sous le titre (sur les patients affichés) */
  protected readonly stats = computed(() => {
    const ages = this.patients().map((p) => ageOf(p.dateNaissance));
    return {
      total: ages.length,
      averageAge: ages.length ? Math.round(ages.reduce((sum, age) => sum + age, 0) / ages.length) : null,
      over80: ages.filter((age) => age >= 80).length,
    };
  });

  protected onSearch(value: string): void {
    this.query.set(value);
  }

  protected clearSearch(): void {
    this.query.set('');
  }

  protected retry(): void {
    this.reload$.next();
  }

  protected open(patient: Patient): void {
    this.router.navigate([patient.id], { relativeTo: this.route });
  }

  protected create(): void {
    this.dialog.open<PatientFormDialog, PatientFormData, Patient>(PatientFormDialog, {
      width: '640px', maxWidth: '95vw', autoFocus: 'first-tabbable', data: {},
    }).afterClosed().pipe(filter(Boolean)).subscribe((patient) => {
      // la fiche est créée : on ouvre son dossier pour compléter le dossier médical et les contacts
      this.open(patient);
    });
  }

  protected remove(patient: Patient, event: Event): void {
    event.stopPropagation();
    this.dialog.open<ConfirmDialog, ConfirmData, boolean>(ConfirmDialog, {
      width: '440px',
      data: {
        title: `Supprimer ${fullName(patient)} ?`,
        message: 'La fiche, le dossier médical et les contacts d\'urgence du patient seront supprimés. '
          + 'Son compte est conservé. Cette action est définitive.',
        confirmLabel: 'Supprimer',
      },
    }).afterClosed().pipe(filter(Boolean), switchMap(() => this.api.delete(patient.id))).subscribe({
      next: () => {
        this.notify.success(`${fullName(patient)} supprimé(e)`);
        this.reload$.next();
      },
      error: (error) => this.notify.error(error, 'Suppression impossible'),
    });
  }
}
