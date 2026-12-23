import { Routes } from '@angular/router';

/** Écrans du Hospital Service (Farah Abidi), espace Hôpital */
export const HOSPITAL_ROUTES: Routes = [
  {
    path: 'arrivees',
    title: 'Arrivées · Najda',
    loadComponent: () => import('./pages/arrivals').then((m) => m.Arrivals),
  },
  { path: 'lits', title: 'Lits · Najda', loadComponent: () => import('./pages/beds').then((m) => m.Beds) },
  {
    path: 'equipements',
    title: 'Équipements · Najda',
    loadComponent: () => import('./pages/equipment').then((m) => m.EquipmentPage),
  },
  { path: '', pathMatch: 'full', redirectTo: 'arrivees' },
];
