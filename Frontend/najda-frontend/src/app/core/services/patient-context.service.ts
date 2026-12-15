import { inject, Injectable, signal } from '@angular/core';

import { AuthService } from '../auth/auth.service';

/**
 * Patient actuellement consulté.
 * - Famille et personne âgée : fixé par le compte Keycloak (claim patient_id), impossible à changer.
 * - Personnel et administrateur : choisi dans la barre du haut.
 */
@Injectable({ providedIn: 'root' })
export class PatientContextService {
  private readonly ownPatient = inject(AuthService).restrictedPatient;

  /** true si le compte est limité à un seul patient */
  readonly locked = this.ownPatient !== null;
  readonly patientId = signal<number>(this.ownPatient ?? 1);

  select(patientId: number): void {
    if (!this.locked && Number.isInteger(patientId) && patientId > 0) {
      this.patientId.set(patientId);
    }
  }
}
