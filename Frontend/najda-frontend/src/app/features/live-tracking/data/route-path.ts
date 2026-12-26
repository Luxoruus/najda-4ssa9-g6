import { inject, Signal } from '@angular/core';
import { toObservable, toSignal } from '@angular/core/rxjs-interop';
import { catchError, distinctUntilChanged, map, of, startWith, switchMap } from 'rxjs';

import { haversineMeters, OFF_ROUTE_METERS, remainingAlongPath } from './geo';
import { TrackingApi } from './tracking.api';
import { LatLng } from './tracking.models';
import { AmbulanceState } from './tracking.state';

const REROUTE_INTERVAL_MS = 10_000;

/** Change quand il faut un autre itinéraire : autre ambulance, étape ou destination */
function routeKey(a: AmbulanceState | null): string | null {
  return a?.position && a.destination
    ? `${a.id}|${a.targetType}|${a.destination.latitude}|${a.destination.longitude}`
    : null;
}

/**
 * Tracé de l'itinéraire de l'ambulance affichée (vide s'il n'y en a pas). Il n'est recalculé que si
 * la clé change, ou si l'ambulance est sortie du tracé. À appeler dans un contexte d'injection.
 */
export function injectRoutePath(ambulance: Signal<AmbulanceState | null>): Signal<LatLng[]> {
  const api = inject(TrackingApi);
  let path: LatLng[] = [];
  let requestedAt = 0;
  let lastPosition: LatLng | null = null;

  const isOffRoute = (a: AmbulanceState | null) => {
    if (!a?.position) {
      return false;
    }
    // un saut (position envoyée à la main) ne doit pas attendre le délai anti-rafale
    const jumped = !!lastPosition && haversineMeters(lastPosition, a.position) > OFF_ROUTE_METERS;
    lastPosition = a.position;
    return path.length > 1 && !a.arrived
      && (jumped || Date.now() - requestedAt > REROUTE_INTERVAL_MS)
      && remainingAlongPath(path, a.position) === null;
  };

  return toSignal(
    toObservable(ambulance).pipe(
      distinctUntilChanged((previous, next) => routeKey(previous) === routeKey(next) && !isOffRoute(next)),
      switchMap((a) => {
        path = [];
        lastPosition = a?.position ?? null;
        if (!routeKey(a)) {
          return of<LatLng[]>([]);
        }
        requestedAt = Date.now();
        return api.calculateRoute({
          ambulanceId: a!.id, incidentId: a!.incidentId, origin: a!.position!, destination: a!.destination!,
        }).pipe(
          map((route) => (path = route.pathPoints)),
          catchError(() => of<LatLng[]>([])),
          startWith<LatLng[]>([]),
        );
      }),
    ),
    { initialValue: [] },
  );
}
