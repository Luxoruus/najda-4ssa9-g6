/**
 * Connexion Keycloak (dossier technique 4.3) : realm « najda », client public « najda-frontend »
 * (connexion OpenID Connect avec PKCE, aucun secret dans le navigateur).
 *
 * enabled: false → application ouverte sans connexion, comme un administrateur.
 * À utiliser uniquement si la Gateway et les services ont aussi najda.security.enabled=false.
 */
export const AUTH_CONFIG = {
  enabled: true,
  url: 'http://localhost:8180',
  realm: 'najda',
  clientId: 'najda-frontend',
};

/** Rôles Keycloak de Najda */
export type NajdaRole = 'ELDER' | 'FAMILY' | 'OPERATOR' | 'PARAMEDIC' | 'HOSPITAL' | 'ADMIN';

export const ROLE_LABELS: Record<NajdaRole, string> = {
  ELDER: 'Personne âgée',
  FAMILY: 'Famille / aidant',
  OPERATOR: 'Opérateur',
  PARAMEDIC: 'Ambulancier',
  HOSPITAL: 'Hôpital',
  ADMIN: 'Administrateur',
};

/** Page d'accueil de chaque rôle (dans cet ordre de priorité) */
export const ROLE_HOME: [NajdaRole, string][] = [
  ['ADMIN', '/admin/appareils'],
  ['OPERATOR', '/operateur/incidents'],
  ['PARAMEDIC', '/ambulancier'],
  ['HOSPITAL', '/hopital'],
  ['FAMILY', '/famille/signes-vitaux'],
  ['ELDER', '/senior/sos'],
];
