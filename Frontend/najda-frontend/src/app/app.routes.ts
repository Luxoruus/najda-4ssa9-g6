import { inject } from '@angular/core';
import { Routes } from '@angular/router';

import { Shell } from './core/layout/shell';
import { Placeholder } from './features/placeholder/placeholder';
import { AuthService } from './core/auth/auth.service';
import { roleGuard } from './core/auth/role.guard';
import { NoAccess } from './core/auth/no-access';
import { ADMIN_MONITORING_ROUTES, FAMILY_ROUTES } from './features/health-monitoring/health-monitoring.routes';
import { ADMIN_PATIENT_ROUTES, FAMILY_PATIENT_ROUTES, OPERATOR_PATIENT_ROUTES } from './features/patient/patient.routes';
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
 * roleGuard + data.roles : seul le rôle de l'espace (et l'administrateur) peut l'ouvrir.
 */
export const routes: Routes = [
  // Espace personne âgée : plein écran, sans la barre de navigation (interface la plus simple possible)
  {
    path: 'senior/sos',
    title: 'SOS · Najda',
    canActivate: [roleGuard],
    data: { roles: ['ELDER', 'ADMIN'] },
    loadComponent: () => import('./features/health-monitoring/pages/sos').then((m) => m.Sos),
  },
  { path: 'acces-refuse', title: 'Accès refusé · Najda', component: NoAccess },
  { path: 'senior', pathMatch: 'full', redirectTo: 'senior/sos' },
  {
    path: '',
    component: Shell,
    children: [
      {
        path: 'famille', canActivate: [roleGuard], data: { roles: ['FAMILY', 'ADMIN'] },
        children: [...FAMILY_ROUTES, ...FAMILY_NOTIFICATION_ROUTES],
      },
      {
        path: 'operateur', canActivate: [roleGuard], data: { roles: ['OPERATOR', 'ADMIN'] },
        children: [...OPERATOR_ROUTES, ...OPERATOR_DISPATCH_ROUTES, ...OPERATOR_NOTIFICATION_ROUTES],
      },
      {
        path: 'ambulancier', canActivate: [roleGuard], data: { roles: ['PARAMEDIC', 'ADMIN'] },
        children: PARAMEDIC_ROUTES,
      },
      {
        path: 'hopital',
        canActivate: [roleGuard],
        component: Placeholder,
        title: 'Hôpital · Najda',
        data: {
          roles: ['HOSPITAL', 'ADMIN'],
          title: 'Arrivées', subtitle: 'Patients en route vers l\'établissement.',
          icon: 'local_hospital', service: 'Hospital Service', art: 'shield',
        },
      },
      {
        path: 'admin', canActivate: [roleGuard], data: { roles: ['ADMIN'] },
        children: [...ADMIN_MONITORING_ROUTES, ...ADMIN_DISPATCH_ROUTES, ...ADMIN_PATIENT_ROUTES],
      },
      // Patient (Nour) : pages ajoutées aux espaces Famille et Opérateur. Déclarées à part pour ne pas
      // modifier les lignes des autres membres : si aucune page de l'espace ne correspond à l'adresse,
      // le routeur essaie ces entrées (même chemin, même rôle).
      {
        path: 'famille', canActivate: [roleGuard], data: { roles: ['FAMILY', 'ADMIN'] },
        children: FAMILY_PATIENT_ROUTES,
      },
      {
        path: 'operateur', canActivate: [roleGuard], data: { roles: ['OPERATOR', 'ADMIN'] },
        children: OPERATOR_PATIENT_ROUTES,
      },
      // accueil : l'espace du rôle de l'utilisateur connecté
      { path: '', pathMatch: 'full', redirectTo: () => inject(AuthService).homePath },
    ],
  },
  { path: '**', redirectTo: '' },
];
