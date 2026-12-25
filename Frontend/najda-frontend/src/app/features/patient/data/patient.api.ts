import { inject, Injectable } from '@angular/core';
import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { catchError, Observable, of, throwError } from 'rxjs';

import {
  EmergencyContact, EmergencyContactRequest, MedicalRecord, MedicalRecordRequest, Patient, PatientCreateRequest,
  PatientRequest, UserAccount, UserCreateRequest,
} from './patient.models';

/** Client REST du Patient Service (URL relatives : le proxy envoie /api vers l'API Gateway) */
@Injectable({ providedIn: 'root' })
export class PatientApi {
  private readonly http = inject(HttpClient);
  private readonly base = '/api/patients';

  // --- Fiches patients ---

  list(): Observable<Patient[]> {
    return this.http.get<Patient[]>(this.base);
  }

  /** Recherche dans le nom ou le prénom (le service refuse un texte vide) */
  search(text: string): Observable<Patient[]> {
    return this.http.get<Patient[]>(`${this.base}/search`, { params: { q: text } });
  }

  get(id: number): Observable<Patient> {
    return this.http.get<Patient>(`${this.base}/${id}`);
  }

  create(request: PatientCreateRequest): Observable<Patient> {
    return this.http.post<Patient>(this.base, request);
  }

  update(id: number, request: PatientRequest): Observable<Patient> {
    return this.http.put<Patient>(`${this.base}/${id}`, request);
  }

  /** Supprime aussi le dossier médical et les contacts d'urgence du patient */
  delete(id: number): Observable<void> {
    return this.http.delete<void>(`${this.base}/${id}`);
  }

  // --- Dossier médical ---

  /** null si le patient n'a pas encore de dossier (404) */
  getMedicalRecord(patientId: number): Observable<MedicalRecord | null> {
    return this.http.get<MedicalRecord>(`${this.base}/${patientId}/medical-record`).pipe(
      catchError((error: HttpErrorResponse) => error.status === 404 && isNoRecord(error)
        ? of(null)
        : throwError(() => error)),
    );
  }

  /** Crée le dossier ou le remplace */
  saveMedicalRecord(patientId: number, request: MedicalRecordRequest): Observable<MedicalRecord> {
    return this.http.put<MedicalRecord>(`${this.base}/${patientId}/medical-record`, request);
  }

  deleteMedicalRecord(patientId: number): Observable<void> {
    return this.http.delete<void>(`${this.base}/${patientId}/medical-record`);
  }

  // --- Contacts d'urgence ---

  listContacts(patientId: number): Observable<EmergencyContact[]> {
    return this.http.get<EmergencyContact[]>(`${this.base}/${patientId}/emergency-contacts`);
  }

  createContact(patientId: number, request: EmergencyContactRequest): Observable<EmergencyContact> {
    return this.http.post<EmergencyContact>(`${this.base}/${patientId}/emergency-contacts`, request);
  }

  updateContact(patientId: number, contactId: number, request: EmergencyContactRequest): Observable<EmergencyContact> {
    return this.http.put<EmergencyContact>(`${this.base}/${patientId}/emergency-contacts/${contactId}`, request);
  }

  deleteContact(patientId: number, contactId: number): Observable<void> {
    return this.http.delete<void>(`${this.base}/${patientId}/emergency-contacts/${contactId}`);
  }

  // --- Comptes (Patient.id = User.id : le compte est créé avant la fiche) ---

  createAccount(request: UserCreateRequest): Observable<UserAccount> {
    return this.http.post<UserAccount>('/api/users', request);
  }

  deleteAccount(id: number): Observable<void> {
    return this.http.delete<void>(`/api/users/${id}`);
  }
}

/** Distingue « pas de dossier » (le patient existe) de « patient introuvable » */
function isNoRecord(error: HttpErrorResponse): boolean {
  const detail = (error.error as { detail?: string } | null)?.detail ?? '';
  return detail.toLowerCase().includes('dossier');
}
