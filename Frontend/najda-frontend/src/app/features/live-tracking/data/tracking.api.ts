import { inject, Injectable } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';

import {
  AmbulanceLocation, LatLng, LocationUpdate, NearestAmbulance, RouteRequest, RouteResponse, SimulationRequest,
} from './tracking.models';

/** Appels REST au Live Tracking Service (via l'API Gateway, ou directement avec proxy.tracking.conf.json) */
@Injectable({ providedIn: 'root' })
export class TrackingApi {
  private readonly http = inject(HttpClient);
  private readonly base = '/api/v1/tracking';

  getLocation(ambulanceId: string): Observable<AmbulanceLocation> {
    return this.http.get<AmbulanceLocation>(this.locationUrl(ambulanceId));
  }

  updateLocation(ambulanceId: string, update: LocationUpdate): Observable<AmbulanceLocation> {
    return this.http.put<AmbulanceLocation>(this.locationUrl(ambulanceId), update);
  }

  /** radius en mètres ; le service accepte au plus 50 résultats */
  nearest(center: LatLng, radius: number, limit: number): Observable<NearestAmbulance[]> {
    const params = new HttpParams()
      .set('latitude', center.latitude)
      .set('longitude', center.longitude)
      .set('radius', radius)
      .set('limit', limit);
    return this.http.get<NearestAmbulance[]>(`${this.base}/ambulances/nearest`, { params });
  }

  calculateRoute(request: RouteRequest): Observable<RouteResponse> {
    return this.http.post<RouteResponse>(`${this.base}/routes/calculate`, request);
  }

  startSimulation(request: SimulationRequest): Observable<RouteResponse> {
    return this.http.post<RouteResponse>(`${this.base}/simulator/start`, request);
  }

  stopSimulation(ambulanceId: string): Observable<{ ambulanceId: string; stopped: boolean }> {
    return this.http.post<{ ambulanceId: string; stopped: boolean }>(
      `${this.base}/simulator/stop/${encodeURIComponent(ambulanceId)}`, {});
  }

  private locationUrl(ambulanceId: string): string {
    return `${this.base}/ambulances/${encodeURIComponent(ambulanceId)}/location`;
  }
}
