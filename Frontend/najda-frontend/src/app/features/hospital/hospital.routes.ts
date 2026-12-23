import { Routes } from '@angular/router';

/** Écrans du Hospital Service (Farah Abidi), espace Hôpital */
export const HOSPITAL_ROUTES: Routes = [
  {
    path: '',
    title: 'Arrivées · Najda',
    loadComponent: () => import('./pages/arrivals').then((m) => m.Arrivals),
  },
];
