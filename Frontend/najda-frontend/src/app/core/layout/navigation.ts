/** Menu de l'application : un espace par rôle Keycloak (dossier technique, section 3) */
export interface NavLink {
  label: string;
  path: string;
  icon: string;
}

export interface NavSpace {
  title: string;
  role: string;
  links: NavLink[];
}

export const NAVIGATION: NavSpace[] = [
  {
    title: 'Personne âgée',
    role: 'ELDER',
    links: [{ label: 'Bouton SOS', path: '/senior/sos', icon: 'sos' }],
  },
  {
    title: 'Famille / aidant',
    role: 'FAMILY',
    links: [
      { label: 'Signes vitaux', path: '/famille/signes-vitaux', icon: 'monitor_heart' },
      { label: 'Alertes', path: '/famille/alertes', icon: 'notifications_active' },
      { label: 'Messages', path: '/famille/messages', icon: 'sms' },
    ],
  },
  {
    title: 'Opérateur',
    role: 'OPERATOR',
    links: [
      { label: 'Incidents', path: '/operateur/incidents', icon: 'emergency' },
      { label: 'Dispatches', path: '/operateur/dispatches', icon: 'local_shipping' },
      { label: 'Notifications', path: '/operateur/notifications', icon: 'notifications' },
    ],
  },
  {
    title: 'Ambulancier',
    role: 'PARAMEDIC',
    links: [{ label: 'Ma mission', path: '/ambulancier', icon: 'ambulance' }],
  },
  {
    title: 'Hôpital',
    role: 'HOSPITAL',
    links: [{ label: 'Arrivées', path: '/hopital', icon: 'local_hospital' }],
  },
  {
    title: 'Administration',
    role: 'ADMIN',
    links: [
      { label: 'Appareils', path: '/admin/appareils', icon: 'watch' },
      { label: 'Seuils vitaux', path: '/admin/seuils', icon: 'tune' },
      { label: 'Ambulances', path: '/admin/ambulances', icon: 'airport_shuttle' },
      { label: 'Équipages', path: '/admin/equipages', icon: 'groups' },
    ],
  },
];
