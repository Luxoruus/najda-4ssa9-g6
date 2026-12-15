import { Routes } from '@angular/router';

/** Écrans du Notification Service, répartis dans les espaces opérateur et famille */
export const OPERATOR_NOTIFICATION_ROUTES: Routes = [
  {
    path: 'notifications',
    title: 'Notifications · Najda',
    loadComponent: () => import('./pages/notifications').then((m) => m.Notifications),
  },
];

export const FAMILY_NOTIFICATION_ROUTES: Routes = [
  {
    path: 'messages',
    title: 'Messages · Najda',
    loadComponent: () => import('./pages/notifications').then((m) => m.Notifications),
    data: {
      heading: 'Messages reçus',
      subtitle: 'SMS et notifications envoyés par Najda pour votre proche',
      familyView: true,
    },
  },
];
