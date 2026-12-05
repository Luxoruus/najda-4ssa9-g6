import { Routes } from '@angular/router';

import { Shell } from './core/layout/shell';
import { Placeholder } from './features/placeholder/placeholder';
import { ADMIN_MONITORING_ROUTES, FAMILY_ROUTES, SENIOR_ROUTES } from './features/health-monitoring/health-monitoring.routes';

/**
 * Un espace par rôle (ELDER, FAMILY, OPERATOR, PARAMEDIC, HOSPITAL, ADMIN).
 * Chaque membre ajoute ses routes dans son dossier features/<service>/ puis les branche ici.
 * Les guards par rôle seront ajoutés avec Keycloak.
 */
export const routes: Routes = [
  {
    path: '',
    component: Shell,
    children: [
      { path: 'senior', children: SENIOR_ROUTES },
      { path: 'famille', children: FAMILY_ROUTES },
      {
        path: 'operateur',
        component: Placeholder,
        title: 'Opérateur · Najda',
        data: { title: 'Supervision des incidents', owner: 'Khouloud Sagar', service: 'Emergency (Incident) Service' },
      },
      {
        path: 'ambulancier',
        component: Placeholder,
        title: 'Ambulancier · Najda',
        data: { title: 'Mission en cours', owner: 'Meriem Gadrib', service: 'Ambulance & Dispatch Service' },
      },
      {
        path: 'hopital',
        component: Placeholder,
        title: 'Hôpital · Najda',
        data: { title: 'Arrivées et capacités', owner: 'Farah Abidi', service: 'Hospital Service' },
      },
      { path: 'admin', children: ADMIN_MONITORING_ROUTES },
      { path: '', pathMatch: 'full', redirectTo: 'famille/signes-vitaux' },
    ],
  },
  { path: '**', redirectTo: '' },
];
