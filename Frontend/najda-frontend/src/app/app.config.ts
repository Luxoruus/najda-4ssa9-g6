import { ApplicationConfig, inject, provideAppInitializer, provideBrowserGlobalErrorListeners } from '@angular/core';
import { provideHttpClient, withFetch, withInterceptors } from '@angular/common/http';
import { provideRouter, withComponentInputBinding } from '@angular/router';
import { MatIconRegistry } from '@angular/material/icon';
import { MAT_DATE_LOCALE, provideNativeDateAdapter } from '@angular/material/core';
import {
  AutoRefreshTokenService,
  createInterceptorCondition,
  INCLUDE_BEARER_TOKEN_INTERCEPTOR_CONFIG,
  IncludeBearerTokenCondition,
  includeBearerTokenInterceptor,
  provideKeycloak,
  UserActivityService,
  withAutoRefreshToken,
} from 'keycloak-angular';

import { routes } from './app.routes';
import { AUTH_CONFIG } from './core/auth/auth.config';

/**
 * Connexion Keycloak : l'application ne s'affiche qu'une fois l'utilisateur connecté,
 * puis le jeton est ajouté automatiquement aux appels /api et /ws (vers la Gateway)
 * et renouvelé avant son expiration.
 */
const authProviders = AUTH_CONFIG.enabled
  ? [
    provideKeycloak({
      config: { url: AUTH_CONFIG.url, realm: AUTH_CONFIG.realm, clientId: AUTH_CONFIG.clientId },
      initOptions: { onLoad: 'login-required', pkceMethod: 'S256', checkLoginIframe: false },
      // 'none' : pas de déconnexion automatique, pour qu'une personne âgée garde toujours son bouton SOS
      features: [withAutoRefreshToken({ onInactivityTimeout: 'none' })],
      providers: [AutoRefreshTokenService, UserActivityService],
    }),
    {
      provide: INCLUDE_BEARER_TOKEN_INTERCEPTOR_CONFIG,
      useValue: [createInterceptorCondition<IncludeBearerTokenCondition>({ urlPattern: /^\/(api|ws)\//i })],
    },
  ]
  : [];

export const appConfig: ApplicationConfig = {
  providers: [
    provideBrowserGlobalErrorListeners(),
    ...authProviders,
    provideRouter(routes, withComponentInputBinding()),
    provideHttpClient(withFetch(), withInterceptors(AUTH_CONFIG.enabled ? [includeBearerTokenInterceptor] : [])),
    provideNativeDateAdapter(),
    { provide: MAT_DATE_LOCALE, useValue: 'fr-FR' },
    // Icônes Material Symbols (chargées dans index.html)
    provideAppInitializer(() => {
      inject(MatIconRegistry).setDefaultFontSetClass('material-symbols-outlined');
    }),
  ],
};
