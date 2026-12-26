import { Component, computed, effect, inject, input, signal } from '@angular/core';
import { DatePipe, NgTemplateOutlet } from '@angular/common';
import { toObservable, toSignal } from '@angular/core/rxjs-interop';
import { HttpErrorResponse } from '@angular/common/http';
import { Router, RouterLink } from '@angular/router';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { catchError, filter, forkJoin, map, merge, of, startWith, Subject, switchMap } from 'rxjs';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatAutocompleteModule } from '@angular/material/autocomplete';
import { MatTooltipModule } from '@angular/material/tooltip';
import { MatDialog } from '@angular/material/dialog';

import { PatientApi } from '../data/patient.api';
import {
  ageOf, BLOOD_GROUPS, CONTACT_LINKS, EmergencyContact, fullName, initialsOf, MedicalRecord, Patient, PHONE_PATTERN,
  splitList,
} from '../data/patient.models';
import { PatientFormData, PatientFormDialog } from '../components/patient-form-dialog';
import { AuthService } from '../../../core/auth/auth.service';
import { PatientContextService } from '../../../core/services/patient-context.service';
import { NotificationService } from '../../../core/services/notification.service';
import { PageHeader } from '../../../shared/ui/page-header';
import { StatePanel } from '../../../shared/ui/state-panel';
import { ConfirmData, ConfirmDialog } from '../../../shared/ui/confirm-dialog';

type RecordState =
  | { status: 'ok'; patient: Patient; record: MedicalRecord | null; contacts: EmergencyContact[] }
  | { status: 'not-found' | 'forbidden' | 'unreachable' };

/**
 * Dossier d'un patient : identité, dossier médical et contacts d'urgence (Patient Service).
 * - Administrateur : tout se modifie depuis cette page.
 * - Opérateur (readOnly) et famille (ownPatient : son proche, fixé par Keycloak) : consultation seule.
 */
@Component({
  selector: 'app-patient-record',
  imports: [
    DatePipe, NgTemplateOutlet, RouterLink, ReactiveFormsModule, MatButtonModule, MatIconModule, MatFormFieldModule, MatInputModule,
    MatAutocompleteModule, MatTooltipModule, PageHeader, StatePanel,
  ],
  templateUrl: './patient-record.html',
  styleUrl: './patient-record.scss',
})
export class PatientRecord {
  private readonly api = inject(PatientApi);
  private readonly notify = inject(NotificationService);
  private readonly dialog = inject(MatDialog);
  private readonly router = inject(Router);
  private readonly auth = inject(AuthService);
  private readonly patientContext = inject(PatientContextService);
  private readonly fb = inject(FormBuilder);

  /** Paramètre de route :id */
  readonly id = input<string>();
  /** Route data : consultation seule */
  readonly readOnly = input(false);
  /** Route data : page « Mon proche » de la famille (patient du compte Keycloak) */
  readonly ownPatient = input(false);

  protected readonly patientId = computed(() => this.ownPatient() ? this.patientContext.patientId() : Number(this.id()));
  protected readonly canEdit = computed(() => !this.readOnly() && this.auth.isAdmin);
  /** Lien vers les signes vitaux (Health Monitoring), dans l'espace famille */
  protected readonly canSeeVitals = this.auth.hasAnyRole(['FAMILY', 'ADMIN']);

  protected readonly bloodGroups = BLOOD_GROUPS;
  protected readonly contactLinks = CONTACT_LINKS;
  protected readonly initialsOf = initialsOf;

  private readonly reload$ = new Subject<void>();

  private readonly state = toSignal(
    merge(toObservable(this.patientId), this.reload$.pipe(map(() => this.patientId()))).pipe(
      switchMap((id) => {
        if (!Number.isInteger(id) || id <= 0) {
          return of<RecordState>({ status: 'not-found' });
        }
        return forkJoin({
          patient: this.api.get(id),
          record: this.api.getMedicalRecord(id),
          contacts: this.api.listContacts(id),
        }).pipe(
          map((data): RecordState => ({ status: 'ok', ...data })),
          catchError((error: HttpErrorResponse) => of<RecordState>({
            status: error.status === 404 ? 'not-found' : error.status === 403 ? 'forbidden' : 'unreachable',
          })),
          startWith(undefined),
        );
      }),
    ),
  );

  protected readonly loading = computed(() => this.state() === undefined);
  protected readonly status = computed(() => this.state()?.status);
  protected readonly patient = computed(() => { const s = this.state(); return s?.status === 'ok' ? s.patient : null; });
  protected readonly record = computed(() => { const s = this.state(); return s?.status === 'ok' ? s.record : null; });
  protected readonly contacts = computed(() => { const s = this.state(); return s?.status === 'ok' ? s.contacts : []; });

  protected readonly name = computed(() => { const p = this.patient(); return p ? fullName(p) : ''; });
  protected readonly age = computed(() => { const p = this.patient(); return p ? ageOf(p.dateNaissance) : null; });
  /** Le nom, l'âge et le numéro sont dans la carte d'identité : le titre reste général */
  protected readonly subtitle = computed(() => this.ownPatient()
    ? 'La fiche de votre proche, son dossier médical et les personnes à prévenir.'
    : 'Identité, dossier médical et contacts d\'urgence du patient.');
  /** Retour à la liste de l'espace (opérateur en consultation, sinon administrateur) */
  protected readonly backLink = computed(() => this.readOnly() ? '/operateur/patients' : '/admin/patients');
  protected readonly allergies = computed(() => splitList(this.record()?.allergies));
  protected readonly antecedents = computed(() => splitList(this.record()?.antecedents));
  protected readonly treatments = computed(() => splitList(this.record()?.traitements));

  constructor() {
    // le personnel qui ouvre un dossier en fait le « patient consulté » de la barre du haut
    effect(() => {
      const patient = this.patient();
      if (patient && !this.patientContext.locked) {
        this.patientContext.select(patient.id);
      }
    });
  }

  protected retry(): void {
    this.reload$.next();
  }

  // ---------- Fiche ----------

  protected editPatient(): void {
    const patient = this.patient();
    if (!patient) {
      return;
    }
    this.dialog.open<PatientFormDialog, PatientFormData, Patient>(PatientFormDialog, {
      width: '640px', maxWidth: '95vw', data: { patient },
    }).afterClosed().pipe(filter(Boolean)).subscribe(() => this.reload$.next());
  }

  protected deletePatient(): void {
    const patient = this.patient();
    if (!patient) {
      return;
    }
    this.dialog.open<ConfirmDialog, ConfirmData, boolean>(ConfirmDialog, {
      width: '440px',
      data: {
        title: `Supprimer ${fullName(patient)} ?`,
        message: 'La fiche, le dossier médical et les contacts d\'urgence seront supprimés. Cette action est définitive.',
        confirmLabel: 'Supprimer',
      },
    }).afterClosed().pipe(filter(Boolean), switchMap(() => this.api.delete(patient.id))).subscribe({
      next: () => {
        this.notify.success(`${fullName(patient)} supprimé(e)`);
        this.router.navigateByUrl('/admin/patients');
      },
      error: (error) => this.notify.error(error, 'Suppression impossible'),
    });
  }

  protected openVitals(): void {
    const patient = this.patient();
    if (patient && !this.patientContext.locked) {
      this.patientContext.select(patient.id);
    }
    this.router.navigateByUrl('/famille/signes-vitaux');
  }

  // ---------- Dossier médical ----------

  protected readonly editingRecord = signal(false);
  protected readonly savingRecord = signal(false);
  protected readonly recordForm = this.fb.nonNullable.group({
    groupeSanguin: [null as string | null],
    allergies: ['', Validators.maxLength(1000)],
    antecedents: ['', Validators.maxLength(2000)],
    traitements: ['', Validators.maxLength(2000)],
  });

  protected startRecordEdit(): void {
    const record = this.record();
    this.recordForm.reset({
      groupeSanguin: record?.groupeSanguin ?? null,
      allergies: record?.allergies ?? '',
      antecedents: record?.antecedents ?? '',
      traitements: record?.traitements ?? '',
    });
    this.editingRecord.set(true);
  }

  protected toggleBloodGroup(group: string): void {
    const control = this.recordForm.controls.groupeSanguin;
    control.setValue(control.value === group ? null : group);
  }

  protected saveRecord(): void {
    if (this.recordForm.invalid) {
      this.recordForm.markAllAsTouched();
      return;
    }
    const raw = this.recordForm.getRawValue();
    const existed = !!this.record();
    const clean = (text: string) => text.trim() || null;
    this.savingRecord.set(true);
    this.api.saveMedicalRecord(this.patientId(), {
      groupeSanguin: raw.groupeSanguin,
      allergies: clean(raw.allergies),
      antecedents: clean(raw.antecedents),
      traitements: clean(raw.traitements),
    }).subscribe({
      next: () => {
        this.notify.success(existed ? 'Dossier médical mis à jour' : 'Dossier médical créé');
        this.savingRecord.set(false);
        this.editingRecord.set(false);
        this.reload$.next();
      },
      error: (error) => {
        this.notify.error(error, 'Enregistrement du dossier impossible');
        this.savingRecord.set(false);
      },
    });
  }

  protected deleteRecord(): void {
    this.dialog.open<ConfirmDialog, ConfirmData, boolean>(ConfirmDialog, {
      width: '420px',
      data: {
        title: 'Supprimer le dossier médical ?',
        message: 'Groupe sanguin, allergies, antécédents et traitements seront effacés. La fiche du patient est conservée.',
        confirmLabel: 'Supprimer',
      },
    }).afterClosed().pipe(filter(Boolean), switchMap(() => this.api.deleteMedicalRecord(this.patientId()))).subscribe({
      next: () => {
        this.notify.success('Dossier médical supprimé');
        this.reload$.next();
      },
      error: (error) => this.notify.error(error, 'Suppression impossible'),
    });
  }

  // ---------- Contacts d'urgence ----------

  /** Contact en cours de modification ; 'new' pour un ajout */
  protected readonly editingContact = signal<number | 'new' | null>(null);
  protected readonly savingContact = signal(false);
  protected readonly contactForm = this.fb.nonNullable.group({
    nom: ['', [Validators.required, Validators.maxLength(100)]],
    telephone: ['', [Validators.required, Validators.pattern(PHONE_PATTERN)]],
    lien: ['', [Validators.required, Validators.maxLength(50)]],
  });

  protected startContactEdit(contact: EmergencyContact | null): void {
    this.contactForm.reset({
      nom: contact?.nom ?? '',
      telephone: contact?.telephone ?? '',
      lien: contact?.lien ?? '',
    });
    this.editingContact.set(contact ? contact.id : 'new');
  }

  protected cancelContactEdit(): void {
    this.editingContact.set(null);
  }

  protected saveContact(): void {
    if (this.contactForm.invalid) {
      this.contactForm.markAllAsTouched();
      return;
    }
    const raw = this.contactForm.getRawValue();
    const request = { nom: raw.nom.trim(), telephone: raw.telephone.trim(), lien: raw.lien.trim() };
    const editing = this.editingContact();
    this.savingContact.set(true);
    const request$ = editing === 'new'
      ? this.api.createContact(this.patientId(), request)
      : this.api.updateContact(this.patientId(), editing!, request);
    request$.subscribe({
      next: (contact) => {
        this.notify.success(editing === 'new' ? `${contact.nom} ajouté(e) aux contacts` : 'Contact mis à jour');
        this.savingContact.set(false);
        this.editingContact.set(null);
        this.reload$.next();
      },
      error: (error) => {
        this.notify.error(error, 'Enregistrement du contact impossible');
        this.savingContact.set(false);
      },
    });
  }

  protected deleteContact(contact: EmergencyContact): void {
    this.dialog.open<ConfirmDialog, ConfirmData, boolean>(ConfirmDialog, {
      width: '420px',
      data: {
        title: `Retirer ${contact.nom} ?`,
        message: 'Cette personne ne sera plus prévenue en cas d\'urgence.',
        confirmLabel: 'Retirer',
      },
    }).afterClosed().pipe(
      filter(Boolean),
      switchMap(() => this.api.deleteContact(this.patientId(), contact.id)),
    ).subscribe({
      next: () => {
        this.notify.success(`${contact.nom} retiré(e) des contacts`);
        this.reload$.next();
      },
      error: (error) => this.notify.error(error, 'Suppression impossible'),
    });
  }
}
