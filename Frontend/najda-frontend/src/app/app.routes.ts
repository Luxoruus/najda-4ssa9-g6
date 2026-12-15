import { Routes } from '@angular/router';

import { Shell } from './core/layout/shell';
import { Placeholder } from './features/placeholder/placeholder';
import { ADMIN_MONITORING_ROUTES, FAMILY_ROUTES } from './features/health-monitoring/health-monitoring.routes';

/**
 * Un espace par rôle (ELDER, FAMILY, OPERATOR, PARAMEDIC, HOSPITAL, ADMIN).
 * Chaque membre ajoute ses routes dans son dossier features/<service>/ puis les branche ici.
 * Les guards par rôle seront ajoutés avec Keycloak.
 */
export const routes: Routes = [
  // Espace personne âgée : plein écran, sans la barre de navigation (interface la plus simple possible)
  {
    path: 'senior/sos',
    title: 'SOS · Najda',
    loadComponent: () => import('./features/health-monitoring/pages/sos').then((m) => m.Sos),
  },
  { path: 'senior', pathMatch: 'full', redirectTo: 'senior/sos' },
  {
    path: '',
    component: Shell,
    children: [
      { path: 'famille', children: FAMILY_ROUTES },
      {
        path: 'operateur',
        component: Placeholder,
        title: 'Opérateur · Najda',
        data: {
          title: 'Incidents', subtitle: 'Supervision des incidents et coordination des secours.',
          icon: 'support_agent', service: 'Emergency (Incident) Service',
        },
      },
      {
        path: 'ambulancier',
        component: Placeholder,
        title: 'Ambulancier · Najda',
        data: {
          title: 'Ma mission', subtitle: 'Mission en cours et itinéraire vers le patient.',
          icon: 'ambulance', service: 'Ambulance & Dispatch Service',
        },
      },
      {
        path: 'hopital',
        component: Placeholder,
        title: 'Hôpital · Najda',
        data: {
          title: 'Arrivées', subtitle: 'Patients en route vers l\'établissement.',
          icon: 'local_hospital', service: 'Hospital Service',
        },
      },
      { path: 'admin', children: ADMIN_MONITORING_ROUTES },
      { path: '', pathMatch: 'full', redirectTo: 'famille/signes-vitaux' },
    ],
  },
  { path: '**', redirectTo: '' },
];
