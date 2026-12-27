/** Calculs de distance et mise en forme (français) */
import { LatLng } from './tracking.models';

const EARTH_RADIUS_M = 6_371_000;
/** Au-delà de cet écart, l'ambulance n'est plus considérée sur l'itinéraire */
export const OFF_ROUTE_METERS = 300;

const rad = (degrees: number) => (degrees * Math.PI) / 180;

export function haversineMeters(a: LatLng, b: LatLng): number {
  const dLat = rad(b.latitude - a.latitude);
  const dLng = rad(b.longitude - a.longitude);
  const h = Math.sin(dLat / 2) ** 2
    + Math.cos(rad(a.latitude)) * Math.cos(rad(b.latitude)) * Math.sin(dLng / 2) ** 2;
  return 2 * EARTH_RADIUS_M * Math.asin(Math.sqrt(h));
}

/**
 * Distance restante le long de l'itinéraire : on projette la position sur le segment le plus proche,
 * puis on additionne ce qui reste. null s'il n'y a pas d'itinéraire ou si l'ambulance en est sortie.
 */
export function remainingAlongPath(path: LatLng[], position: LatLng): number | null {
  let best: { offset: number; index: number; point: LatLng } | null = null;
  // à l'échelle d'une ville, un repère plan centré sur la position suffit
  const scale = Math.cos(rad(position.latitude));
  for (let i = 0; i < path.length - 1; i++) {
    const a = path[i];
    const b = path[i + 1];
    const dx = (b.longitude - a.longitude) * scale;
    const dy = b.latitude - a.latitude;
    const length = dx * dx + dy * dy;
    const along = length === 0 ? 0 : Math.min(1, Math.max(0,
      ((position.longitude - a.longitude) * scale * dx + (position.latitude - a.latitude) * dy) / length));
    const point = {
      latitude: a.latitude + (b.latitude - a.latitude) * along,
      longitude: a.longitude + (b.longitude - a.longitude) * along,
    };
    const offset = haversineMeters(position, point);
    if (!best || offset < best.offset) {
      best = { offset, index: i, point };
    }
  }
  if (!best || best.offset > OFF_ROUTE_METERS) {
    return null;
  }
  let remaining = haversineMeters(best.point, path[best.index + 1]);
  for (let i = best.index + 1; i < path.length - 1; i++) {
    remaining += haversineMeters(path[i], path[i + 1]);
  }
  return remaining;
}

export function formatDistance(meters: number): string {
  return meters < 1000
    ? `${Math.round(meters / 10) * 10} m`
    : `${(meters / 1000).toLocaleString('fr-FR', { maximumFractionDigits: 1 })} km`;
}

export function formatDuration(seconds: number): string {
  const total = Math.max(0, Math.round(seconds));
  if (total >= 3600) {
    return `${Math.floor(total / 3600)} h ${String(Math.floor((total % 3600) / 60)).padStart(2, '0')} min`;
  }
  if (total >= 60) {
    return `${Math.floor(total / 60)} min ${String(total % 60).padStart(2, '0')} s`;
  }
  return `${total} s`;
}

/** Le service exprime les vitesses en m/s */
export const toKmh = (metersPerSecond: number) => Math.round(metersPerSecond * 3.6);
