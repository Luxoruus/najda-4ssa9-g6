import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { MAT_DIALOG_DATA, MatDialogRef } from '@angular/material/dialog';
import { provideNativeDateAdapter } from '@angular/material/core';
import { PatientFormDialog } from './patient-form-dialog';
import { NotificationService } from '../../../core/services/notification.service';

describe('PatientFormDialog', () => {
  const close = vi.fn();
  const notify = { success: vi.fn(), error: vi.fn() };
  let http: HttpTestingController;

  function open(data: object = {}) {
    TestBed.configureTestingModule({
      imports: [PatientFormDialog],
      providers: [
        // comme app.config.ts (formats de date du calendrier)
        provideHttpClient(), provideHttpClientTesting(), provideNativeDateAdapter(),
        { provide: MatDialogRef, useValue: { close } },
        { provide: MAT_DIALOG_DATA, useValue: data },
        { provide: NotificationService, useValue: notify },
      ],
    });
    http = TestBed.inject(HttpTestingController);
    // eslint-disable-next-line @typescript-eslint/no-explicit-any
    return TestBed.createComponent(PatientFormDialog).componentInstance as any;
  }

  function fill(dialog: { form: { setValue: (v: object) => void } }) {
    dialog.form.setValue({
      email: 'salah.gharbi@najda.test', motDePasse: 'najda2026', prenom: 'Salah', nom: 'Gharbi',
      dateNaissance: new Date(1941, 1, 14), telephone: '+21698000111', adresse: '3 Rue de Carthage',
    });
  }

  beforeEach(() => vi.clearAllMocks());
  afterEach(() => http.verify());

  it('crée le compte puis la fiche avec le même id', () => {
    const dialog = open();
    fill(dialog);
    dialog.save();

    const account = http.expectOne('/api/users');
    expect(account.request.body).toEqual({ email: 'salah.gharbi@najda.test', motDePasse: 'najda2026', role: 'PATIENT' });
    account.flush({ id: 7, email: 'salah.gharbi@najda.test', role: 'PATIENT' });

    const patient = http.expectOne('/api/patients');
    expect(patient.request.body).toMatchObject({ id: 7, nom: 'Gharbi', dateNaissance: '1941-02-14' });
    patient.flush({ id: 7, nom: 'Gharbi', prenom: 'Salah' });

    expect(close).toHaveBeenCalledWith(expect.objectContaining({ id: 7 }));
  });

  it('supprime le compte créé si la fiche est refusée', () => {
    const dialog = open();
    fill(dialog);
    dialog.save();

    http.expectOne('/api/users').flush({ id: 7, email: 'salah.gharbi@najda.test', role: 'PATIENT' });
    http.expectOne('/api/patients').flush({ status: 409, detail: 'Un patient avec l\'id 7 existe déjà' },
      { status: 409, statusText: 'Conflict' });
    const rollback = http.expectOne('/api/users/7');
    expect(rollback.request.method).toBe('DELETE');
    rollback.flush(null);

    expect(close).not.toHaveBeenCalled();
    expect(notify.error).toHaveBeenCalled();
  });

  it('ne demande ni email ni mot de passe pour modifier une fiche', () => {
    const dialog = open({
      patient: { id: 1, nom: 'Sghari', prenom: 'Mongi', dateNaissance: '1944-03-12', telephone: '+21698111222', adresse: 'Tunis' },
    });
    expect(dialog.form.controls.email.disabled).toBe(true);
    dialog.save();
    const request = http.expectOne('/api/patients/1');
    expect(request.request.method).toBe('PUT');
    expect(request.request.body).toEqual({
      nom: 'Sghari', prenom: 'Mongi', dateNaissance: '1944-03-12', telephone: '+21698111222', adresse: 'Tunis',
    });
    request.flush({ id: 1, nom: 'Sghari', prenom: 'Mongi' });
  });
});
