import { Routes } from '@angular/router';

/** Écrans du Health Monitoring Service (Samar Zeidi), répartis dans les espaces par rôle */
export const SENIOR_ROUTES: Routes = [
  { path: 'sos', title: 'SOS · Najda', loadComponent: () => import('./pages/sos').then((m) => m.Sos) },
  { path: '', pathMatch: 'full', redirectTo: 'sos' },
];

export const FAMILY_ROUTES: Routes = [
  {
    path: 'signes-vitaux',
    title: 'Signes vitaux · Najda',
    loadComponent: () => import('./pages/vitals-dashboard').then((m) => m.VitalsDashboard),
  },
  { path: 'alertes', title: 'Alertes · Najda', loadComponent: () => import('./pages/anomalies').then((m) => m.Anomalies) },
  { path: '', pathMatch: 'full', redirectTo: 'signes-vitaux' },
];

export const ADMIN_MONITORING_ROUTES: Routes = [
  { path: 'appareils', title: 'Appareils · Najda', loadComponent: () => import('./pages/devices').then((m) => m.Devices) },
  { path: 'seuils', title: 'Seuils vitaux · Najda', loadComponent: () => import('./pages/thresholds').then((m) => m.Thresholds) },
];
