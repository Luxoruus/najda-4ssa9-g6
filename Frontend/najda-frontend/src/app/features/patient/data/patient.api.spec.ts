import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { PatientApi } from './patient.api';

describe('PatientApi', () => {
  let api: PatientApi;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    api = TestBed.inject(PatientApi);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('renvoie null quand le patient n\'a pas encore de dossier médical', () => {
    let result: unknown = 'pas de réponse';
    api.getMedicalRecord(5).subscribe((record) => (result = record));
    http.expectOne('/api/patients/5/medical-record').flush(
      { status: 404, detail: 'Aucun dossier médical pour le patient 5' }, { status: 404, statusText: 'Not Found' });
    expect(result).toBeNull();
  });

  it('remonte l\'erreur quand c\'est le patient qui est introuvable', () => {
    let status = 0;
    api.getMedicalRecord(99).subscribe({ error: (error) => (status = error.status) });
    http.expectOne('/api/patients/99/medical-record').flush(
      { status: 404, detail: 'Aucun patient avec l\'id 99' }, { status: 404, statusText: 'Not Found' });
    expect(status).toBe(404);
  });

  it('envoie le texte recherché dans le paramètre q', () => {
    api.search('ben').subscribe();
    const request = http.expectOne((r) => r.url === '/api/patients/search');
    expect(request.request.params.get('q')).toBe('ben');
    request.flush([]);
  });
});
