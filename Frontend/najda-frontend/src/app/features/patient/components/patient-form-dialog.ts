import { Component, inject, signal } from '@angular/core';
import { AbstractControl, FormBuilder, ReactiveFormsModule, ValidationErrors, Validators } from '@angular/forms';
import { catchError, of, switchMap, throwError } from 'rxjs';
import { MAT_DIALOG_DATA, MatDialogModule, MatDialogRef } from '@angular/material/dialog';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatDatepickerModule } from '@angular/material/datepicker';
import { DateAdapter } from '@angular/material/core';

import { PatientApi } from '../data/patient.api';
import { fromIsoDate, Patient, PatientRequest, PHONE_PATTERN, toIsoDate } from '../data/patient.models';
import { NotificationService } from '../../../core/services/notification.service';
import { FrenchDateAdapter } from './french-date-adapter';

export interface PatientFormData {
  /** Fiche à modifier ; absente pour un nouveau patient */
  patient?: Patient;
}

/** Date de naissance dans le passé (même règle que @Past côté service) */
function pastDate(control: AbstractControl<Date | null>): ValidationErrors | null {
  const value = control.value;
  return value && value.getTime() >= new Date().setHours(0, 0, 0, 0) ? { future: true } : null;
}

/**
 * Création ou modification d'une fiche patient.
 * Nouveau patient : le compte (rôle PATIENT) est créé d'abord, puis la fiche avec le même id (Patient.id = User.id).
 * Si la fiche est refusée, le compte qui vient d'être créé est supprimé pour ne pas laisser de compte orphelin.
 */
@Component({
  selector: 'app-patient-form-dialog',
  imports: [
    ReactiveFormsModule, MatDialogModule, MatButtonModule, MatIconModule, MatFormFieldModule, MatInputModule,
    MatDatepickerModule,
  ],
  // date de naissance tapée au format JJ/MM/AAAA
  providers: [{ provide: DateAdapter, useClass: FrenchDateAdapter }],
  templateUrl: './patient-form-dialog.html',
  styleUrl: './patient-form-dialog.scss',
})
export class PatientFormDialog {
  private readonly api = inject(PatientApi);
  private readonly notify = inject(NotificationService);
  private readonly dialogRef = inject<MatDialogRef<PatientFormDialog, Patient>>(MatDialogRef);
  protected readonly data = inject<PatientFormData>(MAT_DIALOG_DATA);

  protected readonly editing = !!this.data.patient;
  protected readonly saving = signal(false);
  protected readonly hidePassword = signal(true);
  protected readonly today = new Date();
  protected readonly birthStart = new Date(1945, 0, 1);

  protected readonly form = inject(FormBuilder).nonNullable.group({
    email: ['', [Validators.required, Validators.email, Validators.maxLength(150)]],
    motDePasse: ['', [Validators.required, Validators.minLength(8), Validators.maxLength(72)]],
    prenom: [this.data.patient?.prenom ?? '', [Validators.required, Validators.maxLength(100)]],
    nom: [this.data.patient?.nom ?? '', [Validators.required, Validators.maxLength(100)]],
    dateNaissance: [
      this.data.patient ? fromIsoDate(this.data.patient.dateNaissance) : null as Date | null,
      [Validators.required, pastDate],
    ],
    telephone: [this.data.patient?.telephone ?? '', [Validators.required, Validators.pattern(PHONE_PATTERN)]],
    adresse: [this.data.patient?.adresse ?? '', [Validators.required, Validators.maxLength(255)]],
  });

  constructor() {
    if (this.editing) {
      // le compte existe déjà : seuls l'identité et les coordonnées se modifient ici
      this.form.controls.email.disable();
      this.form.controls.motDePasse.disable();
    }
  }

  protected save(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    const raw = this.form.getRawValue();
    const identity: PatientRequest = {
      nom: raw.nom.trim(),
      prenom: raw.prenom.trim(),
      dateNaissance: toIsoDate(raw.dateNaissance!),
      telephone: raw.telephone.trim(),
      adresse: raw.adresse.trim(),
    };
    this.saving.set(true);

    const request$ = this.editing
      ? this.api.update(this.data.patient!.id, identity)
      : this.api.createAccount({ email: raw.email.trim(), motDePasse: raw.motDePasse, role: 'PATIENT' }).pipe(
        switchMap((account) => this.api.create({ id: account.id, ...identity }).pipe(
          // fiche refusée : on retire le compte créé à l'instant, puis on affiche l'erreur de la fiche
          catchError((error) => this.api.deleteAccount(account.id).pipe(
            catchError(() => of(null)),
            switchMap(() => throwError(() => error)),
          )),
        )),
      );

    request$.subscribe({
      next: (patient) => {
        this.notify.success(this.editing
          ? `Fiche de ${patient.prenom} ${patient.nom} mise à jour`
          : `Patient ${patient.prenom} ${patient.nom} enregistré (n°${patient.id})`);
        this.dialogRef.close(patient);
      },
      error: (error) => {
        this.notify.error(error, this.editing ? 'Modification impossible' : 'Création du patient impossible');
        this.saving.set(false);
      },
    });
  }
}
