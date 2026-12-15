import { Routes } from '@angular/router';

/** Écrans de l'Emergency (Incident) Service (Khouloud Sagar), dans l'espace opérateur */
export const OPERATOR_ROUTES: Routes = [
  {
    path: 'incidents',
    title: 'Incidents · Najda',
    loadComponent: () => import('./pages/incident-board').then((m) => m.IncidentBoard),
  },
  {
    path: 'incidents/:id',
    title: 'Incident · Najda',
    loadComponent: () => import('./pages/incident-detail').then((m) => m.IncidentDetail),
  },
  { path: '', pathMatch: 'full', redirectTo: 'incidents' },
];
