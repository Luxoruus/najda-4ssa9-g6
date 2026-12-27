/**
 * Marqueurs en SVG dans des divIcon : aucune image PNG de Leaflet (leurs chemins cassent au build).
 * Les couleurs viennent des classes CSS (tracking-map.scss).
 */
import * as L from 'leaflet';

import { AmbulanceActivity, TargetType } from '../data/tracking.models';

export interface AmbulanceMarker {
  id: string;
  activity: AmbulanceActivity;
  /** degrés, 0 = nord */
  heading: number;
  speedKmh: number;
  selected: boolean;
}

/** Leaflet insère ce HTML tel quel (sans la protection d'Angular) : tout texte reçu est échappé */
export function escapeHtml(value: string): string {
  return value.replace(/[&<>"']/g, (c) => `&#${c.charCodeAt(0)};`);
}

export function ambulanceHtml(marker: AmbulanceMarker): string {
  const classes = ['lt-amb', `lt-${marker.activity.toLowerCase()}`, marker.selected ? 'lt-selected' : ''];
  const heading = Number.isFinite(marker.heading) ? Math.round(marker.heading) : 0;
  const speed = marker.speedKmh > 0 ? ` · ${marker.speedKmh} km/h` : '';
  return `<span class="${classes.join(' ').trim()}">`
    + '<svg viewBox="0 0 44 44" width="44" height="44" aria-hidden="true">'
    + `<path class="lt-arrow" d="M22 0 L30 12 L14 12 Z" transform="rotate(${heading} 22 22)"/>`
    + '<circle class="lt-body" cx="22" cy="22" r="13"/>'
    + '<path class="lt-cross" d="M19.5 15h5v4.5H29v5h-4.5V29h-5v-4.5H15v-5h4.5z"/>'
    + '</svg>'
    + `<span class="lt-label">#${escapeHtml(marker.id)}${speed}</span>`
    + '</span>';
}

const PIN = '<path class="lt-pin-shape" d="M17 1C8.7 1 2 7.6 2 15.8 2 27 17 43 17 43s15-16 15-27.2C32 7.6 25.3 1 17 1z"/>';
const HOSPITAL_GLYPH = '<path class="lt-cross" d="M11 8h3.5v6h5V8H23v16h-3.5v-6.5h-5V24H11z"/>';
const PATIENT_GLYPH = '<circle class="lt-cross" cx="17" cy="11" r="4"/><path class="lt-cross" d="M9.5 24c0-4.6 3.4-7 7.5-7s7.5 2.4 7.5 7z"/>';
const TARGET_GLYPH = '<circle class="lt-cross" cx="17" cy="16" r="6"/>';

export function destinationHtml(targetType: TargetType | null): string {
  const glyph = targetType === 'HOSPITAL' ? HOSPITAL_GLYPH : targetType === 'PATIENT' ? PATIENT_GLYPH : TARGET_GLYPH;
  const kind = targetType?.toLowerCase() ?? 'unknown';
  return `<span class="lt-pin lt-${kind}">`
    + `<svg viewBox="0 0 34 44" width="34" height="44" aria-hidden="true">${PIN}${glyph}</svg></span>`;
}

export function ambulanceIcon(marker: AmbulanceMarker): L.DivIcon {
  return divIcon(ambulanceHtml(marker), [44, 44], [22, 22]);
}

export function destinationIcon(targetType: TargetType | null): L.DivIcon {
  return divIcon(destinationHtml(targetType), [34, 44], [17, 43]);
}

/** Repère d'un point choisi (départ « A », arrivée « B », centre de recherche) */
export function pointIcon(label: string): L.DivIcon {
  return divIcon(`<span class="lt-point">${escapeHtml(label)}</span>`, [26, 26], [13, 13]);
}

function divIcon(html: string, iconSize: [number, number], iconAnchor: [number, number]): L.DivIcon {
  // className remplace le style blanc par défaut de Leaflet
  return L.divIcon({ html, iconSize, iconAnchor, className: 'lt-icon' });
}
