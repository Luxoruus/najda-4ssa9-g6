import { Routes } from '@angular/router';

/** Écrans du Patient Service (Nour Sghari), répartis dans les espaces par rôle */
const patientList = () => import('./pages/patient-list').then((m) => m.PatientList);
const patientRecord = () => import('./pages/patient-record').then((m) => m.PatientRecord);

/** Administrateur : liste, création, modification et suppression */
export const ADMIN_PATIENT_ROUTES: Routes = [
  { path: 'patients', title: 'Patients · Najda', loadComponent: patientList },
  { path: 'patients/:id', title: 'Dossier patient · Najda', loadComponent: patientRecord },
];

/** Opérateur : consultation seule (dossier médical et contacts lors d'un incident) */
export const OPERATOR_PATIENT_ROUTES: Routes = [
  { path: 'patients', title: 'Patients · Najda', loadComponent: patientList, data: { readOnly: true } },
  { path: 'patients/:id', title: 'Dossier patient · Najda', loadComponent: patientRecord, data: { readOnly: true } },
];

/** Famille : la fiche de son proche (patient_id du compte Keycloak), en consultation */
export const FAMILY_PATIENT_ROUTES: Routes = [
  {
    path: 'mon-proche', title: 'Mon proche · Najda', loadComponent: patientRecord,
    data: { readOnly: true, ownPatient: true },
  },
];
