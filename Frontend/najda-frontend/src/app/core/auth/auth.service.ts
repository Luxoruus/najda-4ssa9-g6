import { inject, Injectable } from '@angular/core';
import Keycloak from 'keycloak-js';

import { AUTH_CONFIG, NajdaRole, ROLE_HOME, ROLE_LABELS } from './auth.config';

/** Rôles qui ne sont pas limités à un patient (personnel et administrateur) */
const UNRESTRICTED: NajdaRole[] = ['ADMIN', 'OPERATOR', 'PARAMEDIC', 'HOSPITAL'];

/**
 * Utilisateur connecté : nom, rôles Keycloak, patient associé, déconnexion.
 * L'application n'est affichée qu'après la connexion (onLoad: 'login-required'),
 * donc ces informations sont disponibles dès le démarrage.
 */
@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly keycloak = inject(Keycloak, { optional: true });

  readonly enabled = AUTH_CONFIG.enabled && !!this.keycloak;

  /** Rôles Najda de l'utilisateur (claim realm_access.roles du jeton) */
  get roles(): NajdaRole[] {
    if (!this.enabled) {
      return ['ADMIN'];
    }
    const all = this.keycloak!.realmAccess?.roles ?? [];
    return all.filter((role): role is NajdaRole => role in ROLE_LABELS);
  }

  get displayName(): string {
    if (!this.enabled) {
      return 'Mode sans connexion';
    }
    const token = this.keycloak!.tokenParsed ?? {};
    const fullName = [token['given_name'], token['family_name']].filter(Boolean).join(' ');
    return fullName || token['preferred_username'] || 'Utilisateur';
  }

  get roleLabels(): string {
    return this.roles.map((role) => ROLE_LABELS[role]).join(', ') || 'Aucun rôle Najda';
  }

  hasAnyRole(roles: readonly string[]): boolean {
    return roles.some((role) => this.roles.includes(role as NajdaRole));
  }

  get isAdmin(): boolean {
    return this.hasAnyRole(['ADMIN']);
  }

  /**
   * Patient auquel le compte est limité (famille, personne âgée), lu dans le claim patient_id ;
   * null pour le personnel et l'administrateur, qui peuvent consulter tous les patients.
   */
  get restrictedPatient(): number | null {
    if (!this.enabled || this.hasAnyRole(UNRESTRICTED)) {
      return null;
    }
    const patientId = Number(this.keycloak!.tokenParsed?.['patient_id']);
    return Number.isInteger(patientId) && patientId > 0 ? patientId : null;
  }

  /** Page d'accueil selon le rôle ; /acces-refuse si le compte n'a aucun rôle Najda */
  get homePath(): string {
    return ROLE_HOME.find(([role]) => this.roles.includes(role))?.[1] ?? '/acces-refuse';
  }

  logout(): void {
    this.keycloak?.logout({ redirectUri: window.location.origin });
  }
}
