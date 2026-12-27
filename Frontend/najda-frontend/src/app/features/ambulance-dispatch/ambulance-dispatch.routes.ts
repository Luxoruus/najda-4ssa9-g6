import { Routes } from '@angular/router';

/** Écrans de l'Ambulance & Dispatch Service (Meriem Gadrib) répartis par rôle */
export const PARAMEDIC_ROUTES: Routes = [
  {
    path: '',
    title: 'Ma mission · Najda',
    loadComponent: () => import('./pages/paramedic-mission').then((m) => m.ParamedicMission),
  },
];

export const OPERATOR_DISPATCH_ROUTES: Routes = [
  {
    path: 'dispatches',
    title: 'Dispatches · Najda',
    loadComponent: () => import('./pages/dispatch-center').then((m) => m.DispatchCenter),
  },
];

export const ADMIN_DISPATCH_ROUTES: Routes = [
  {
    path: 'ambulances',
    title: 'Ambulances · Najda',
    loadComponent: () => import('./pages/ambulance-fleet').then((m) => m.AmbulanceFleet),
  },
  {
    path: 'equipages',
    title: 'Équipages · Najda',
    loadComponent: () => import('./pages/crew-management').then((m) => m.CrewManagement),
  },
];
