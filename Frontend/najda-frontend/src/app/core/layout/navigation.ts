/** Navigation : un espace par rôle Keycloak (dossier technique, section 3) */
export interface NavLink {
  label: string;
  path: string;
  icon: string;
}

export interface NavSpace {
  /** Libellé de l'onglet dans la barre du haut */
  label: string;
  icon: string;
  role: string;
  /** Préfixe d'URL de l'espace (sert à savoir quel onglet est actif) */
  basePath: string;
  /** Pages de l'espace (affichées en sous-onglets quand il y en a plusieurs) */
  links: NavLink[];
}

export const NAVIGATION: NavSpace[] = [
  {
    label: 'Personne âgée',
    icon: 'elderly',
    role: 'ELDER',
    basePath: '/senior',
    links: [{ label: 'SOS', path: '/senior/sos', icon: 'sos' }],
  },
  {
    label: 'Famille',
    icon: 'family_restroom',
    role: 'FAMILY',
    basePath: '/famille',
    links: [
      { label: 'Signes vitaux', path: '/famille/signes-vitaux', icon: 'monitor_heart' },
      { label: 'Alertes', path: '/famille/alertes', icon: 'notifications_active' },
      { label: 'Messages', path: '/famille/messages', icon: 'sms' },
      { label: 'Mon proche', path: '/famille/mon-proche', icon: 'badge' },
      { label: 'Suivi ambulance', path: '/famille/suivi', icon: 'location_on' },
    ],
  },
  {
    label: 'Opérateur',
    icon: 'support_agent',
    role: 'OPERATOR',
    basePath: '/operateur',
    links: [
      { label: 'Incidents', path: '/operateur/incidents', icon: 'emergency' },
      { label: 'Dispatches', path: '/operateur/dispatches', icon: 'local_shipping' },
      { label: 'Notifications', path: '/operateur/notifications', icon: 'notifications' },
      { label: 'Patients', path: '/operateur/patients', icon: 'patient_list' },
      { label: 'Suivi en direct', path: '/operateur/suivi', icon: 'map' },
    ],
  },
  {
    label: 'Ambulancier',
    icon: 'ambulance',
    role: 'PARAMEDIC',
    basePath: '/ambulancier',
    links: [{ label: 'Ma mission', path: '/ambulancier', icon: 'ambulance' }],
  },
  {
    label: 'Hôpital',
    icon: 'local_hospital',
    role: 'HOSPITAL',
    basePath: '/hopital',
    links: [
      { label: 'Arrivées', path: '/hopital/arrivees', icon: 'local_hospital' },
      { label: 'Lits', path: '/hopital/lits', icon: 'bed' },
      { label: 'Équipements', path: '/hopital/equipements', icon: 'medical_services' },
    ],
  },
  {
    label: 'Admin',
    icon: 'admin_panel_settings',
    role: 'ADMIN',
    basePath: '/admin',
    links: [
      { label: 'Appareils', path: '/admin/appareils', icon: 'watch' },
      { label: 'Patients', path: '/admin/patients', icon: 'patient_list' },
      { label: 'Seuils vitaux', path: '/admin/seuils', icon: 'tune' },
      { label: 'Ambulances', path: '/admin/ambulances', icon: 'airport_shuttle' },
      { label: 'Équipages', path: '/admin/equipages', icon: 'groups' },
    ],
  },
];
