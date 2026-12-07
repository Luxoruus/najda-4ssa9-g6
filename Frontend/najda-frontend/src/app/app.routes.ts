import { Routes } from '@angular/router';

import { Shell } from './core/layout/shell';
import { Placeholder } from './features/placeholder/placeholder';
import { ADMIN_MONITORING_ROUTES, FAMILY_ROUTES, SENIOR_ROUTES } from './features/health-monitoring/health-monitoring.routes';
import { OPERATOR_ROUTES } from './features/emergency-incident/emergency-incident.routes';
import { FAMILY_NOTIFICATION_ROUTES, OPERATOR_NOTIFICATION_ROUTES } from './features/notifications/notifications.routes';
import {
  ADMIN_DISPATCH_ROUTES,
  OPERATOR_DISPATCH_ROUTES,
  PARAMEDIC_ROUTES,
} from './features/ambulance-dispatch/ambulance-dispatch.routes';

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
      { path: 'famille', children: [...FAMILY_ROUTES, ...FAMILY_NOTIFICATION_ROUTES] },
      { path: 'operateur', children: [...OPERATOR_ROUTES, ...OPERATOR_DISPATCH_ROUTES, ...OPERATOR_NOTIFICATION_ROUTES] },
      { path: 'ambulancier', children: PARAMEDIC_ROUTES },
      {
        path: 'hopital',
        component: Placeholder,
        title: 'Hôpital · Najda',
        data: { title: 'Arrivées et capacités', owner: 'Farah Abidi', service: 'Hospital Service' },
      },
      { path: 'admin', children: [...ADMIN_MONITORING_ROUTES, ...ADMIN_DISPATCH_ROUTES] },
      { path: '', pathMatch: 'full', redirectTo: 'famille/signes-vitaux' },
    ],
  },
  { path: '**', redirectTo: '' },
];
