import { Injectable, signal } from '@angular/core';

/**
 * Patient actuellement consulté (choisi dans la barre du haut).
 * Provisoire : quand le service Patient et Keycloak seront prêts, la liste viendra
 * de GET /api/v1/patients et du compte connecté.
 */
@Injectable({ providedIn: 'root' })
export class PatientContextService {
  readonly patientId = signal<number>(1);

  select(patientId: number): void {
    if (Number.isInteger(patientId) && patientId > 0) {
      this.patientId.set(patientId);
    }
  }
}
