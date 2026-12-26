import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';

import { AuthService } from './auth.service';

/**
 * Guard par rôle : la route déclare data: { roles: ['FAMILY', 'ADMIN'] }.
 * Un utilisateur sans l'un de ces rôles est renvoyé vers la page d'accueil de son propre espace.
 * (Le vrai contrôle d'accès est fait par la Gateway et les services : le guard évite seulement
 * d'afficher une page dont toutes les requêtes seraient refusées.)
 */
export const roleGuard: CanActivateFn = (route) => {
  const auth = inject(AuthService);
  const roles = route.data['roles'] as string[] | undefined;
  if (!roles || auth.hasAnyRole(roles)) {
    return true;
  }
  return inject(Router).parseUrl(auth.homePath);
};
