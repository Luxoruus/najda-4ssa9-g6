/**
 * Bibliothèque d'assets Najda (public/assets/najda) : illustrations 3D générées dans un seul style
 * (fond transparent), utilisées dans toute l'application.
 */
const BASE = 'assets/najda';

export const NAJDA_BRAND = {
  icon: `${BASE}/brand/najda-icon.png`,
} as const;

export const NAJDA_ILLUSTRATIONS = {
  heart: `${BASE}/illustrations/heart.png`,
  heartSmall: `${BASE}/illustrations/heart-small.png`,
  smartwatch: `${BASE}/illustrations/smartwatch.webp`,
  lungs: `${BASE}/illustrations/lungs.png`,
  thermometer: `${BASE}/illustrations/thermometer.png`,
  shield: `${BASE}/illustrations/shield.png`,
  emergency: `${BASE}/illustrations/emergency.png`,
  connectedCare: `${BASE}/illustrations/connected-care.png`,
} as const;

export const NAJDA_VITAL_ICONS = {
  hr: `${BASE}/icons/heart-rate.png`,
  spo2: `${BASE}/icons/spo2.png`,
  temp: `${BASE}/icons/temperature.png`,
  move: `${BASE}/icons/movement.png`,
} as const;

export const NAJDA_STATES = {
  empty: `${BASE}/states/empty.png`,
  alerts: `${BASE}/states/alerts.png`,
  device: `${BASE}/states/no-device.png`,
  offline: `${BASE}/states/offline.png`,
  success: `${BASE}/states/success.png`,
} as const;

export type NajdaStateArt = keyof typeof NAJDA_STATES;
