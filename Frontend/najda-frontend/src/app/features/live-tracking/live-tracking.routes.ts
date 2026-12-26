import { Routes } from '@angular/router';

/** Écrans du Live Tracking Service (Mohamed Dhia Jaziri) : espaces opérateur et famille */
export const OPERATOR_TRACKING_ROUTES: Routes = [
  {
    path: 'suivi',
    title: 'Suivi en direct · Najda',
    loadComponent: () => import('./pages/operator-supervision').then((m) => m.OperatorSupervision),
  },
  {
    path: 'suivi/focus',
    title: 'Suivi ambulance · Najda',
    loadComponent: () => import('./pages/live-tracker').then((m) => m.LiveTracker),
  },
];

export const FAMILY_TRACKING_ROUTES: Routes = [
  {
    path: 'suivi',
    title: 'Suivi ambulance · Najda',
    loadComponent: () => import('./pages/live-tracker').then((m) => m.LiveTracker),
  },
];
