import { inject, Injectable } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';

import {
  Ambulance,
  AmbulanceRequest,
  AmbulanceStatus,
  AmbulanceType,
  AutoDispatchRequest,
  Crew,
  CrewMemberRequest,
  CrewRequest,
  Dispatch,
  DispatchStats,
  DispatchStatus,
  LiveTrackingLocationRequest,
  LiveTrackingLocationResponse,
  ManualDispatchRequest,
  NearestAmbulance,
} from './dispatch.models';

/** Client REST pour Ambulance & Dispatch Service (via API Gateway ou proxy direct :8085) */
@Injectable({ providedIn: 'root' })
export class DispatchApi {
  private readonly http = inject(HttpClient);
  private readonly base = '/api/v1';

  // --- Ambulances ---
  getAmbulances(status?: AmbulanceStatus, type?: AmbulanceType): Observable<Ambulance[]> {
    let params = new HttpParams();
    if (status) params = params.set('status', status);
    if (type) params = params.set('type', type);
    return this.http.get<Ambulance[]>(`${this.base}/ambulances`, { params });
  }

  getAmbulance(id: number): Observable<Ambulance> {
    return this.http.get<Ambulance>(`${this.base}/ambulances/${id}`);
  }

  findNearest(
    lat: number,
    lng: number,
    radiusKm = 25,
    type?: AmbulanceType | null,
    onlyWithActiveCrew = false,
  ): Observable<NearestAmbulance[]> {
    let params = new HttpParams()
      .set('lat', lat)
      .set('lng', lng)
      .set('radiusKm', radiusKm)
      .set('onlyWithActiveCrew', onlyWithActiveCrew);
    if (type) params = params.set('type', type);
    return this.http.get<NearestAmbulance[]>(`${this.base}/ambulances/nearest`, { params });
  }

  createAmbulance(request: AmbulanceRequest): Observable<Ambulance> {
    return this.http.post<Ambulance>(`${this.base}/ambulances`, request);
  }

  updateAmbulance(id: number, request: AmbulanceRequest): Observable<Ambulance> {
    return this.http.put<Ambulance>(`${this.base}/ambulances/${id}`, request);
  }

  updateAmbulanceStatus(id: number, status: AmbulanceStatus): Observable<Ambulance> {
    return this.http.patch<Ambulance>(`${this.base}/ambulances/${id}/status`, { status });
  }

  updateAmbulanceLocation(id: number, latitude: number, longitude: number): Observable<Ambulance> {
    return this.http.patch<Ambulance>(`${this.base}/ambulances/${id}/location`, { latitude, longitude });
  }

  /**
   * Envoie la position GPS vers Live Tracking Service (PUT /api/v1/tracking/ambulances/{id}/location).
   * Live Tracking met à jour la carte WebSocket, recalcule l'ETA et publie PositionUpdated sur RabbitMQ,
   * que Ambulance & Dispatch consomme ensuite pour synchroniser lastPosition dans PostGIS.
   */
  updateLiveTrackingLocation(
    id: number,
    payload: LiveTrackingLocationRequest,
  ): Observable<LiveTrackingLocationResponse> {
    return this.http.put<LiveTrackingLocationResponse>(
      `${this.base}/tracking/ambulances/${id}/location`,
      payload,
    );
  }

  deleteAmbulance(id: number): Observable<void> {
    return this.http.delete<void>(`${this.base}/ambulances/${id}`);
  }

  // --- Équipages ---
  getCrews(active?: boolean, ambulanceId?: number): Observable<Crew[]> {
    let params = new HttpParams();
    if (active !== undefined) params = params.set('active', active);
    if (ambulanceId !== undefined) params = params.set('ambulanceId', ambulanceId);
    return this.http.get<Crew[]>(`${this.base}/crews`, { params });
  }

  createCrew(request: CrewRequest): Observable<Crew> {
    return this.http.post<Crew>(`${this.base}/crews`, request);
  }

  updateCrew(id: number, request: CrewRequest): Observable<Crew> {
    return this.http.put<Crew>(`${this.base}/crews/${id}`, request);
  }

  setCrewActivation(id: number, active: boolean): Observable<Crew> {
    const params = new HttpParams().set('active', active);
    return this.http.patch<Crew>(`${this.base}/crews/${id}/activation`, {}, { params });
  }

  addCrewMember(crewId: number, member: CrewMemberRequest): Observable<Crew> {
    return this.http.post<Crew>(`${this.base}/crews/${crewId}/members`, member);
  }

  removeCrewMember(crewId: number, memberId: number): Observable<Crew> {
    return this.http.delete<Crew>(`${this.base}/crews/${crewId}/members/${memberId}`);
  }

  deleteCrew(id: number): Observable<void> {
    return this.http.delete<void>(`${this.base}/crews/${id}`);
  }

  // --- Dispatches (missions) ---
  getDispatches(filters?: {
    status?: DispatchStatus;
    patientId?: number;
    ambulanceId?: number;
    hospitalId?: number;
    incidentId?: number;
  }): Observable<Dispatch[]> {
    let params = new HttpParams();
    if (filters?.status) params = params.set('status', filters.status);
    if (filters?.patientId !== undefined) params = params.set('patientId', filters.patientId);
    if (filters?.ambulanceId !== undefined) params = params.set('ambulanceId', filters.ambulanceId);
    if (filters?.hospitalId !== undefined) params = params.set('hospitalId', filters.hospitalId);
    if (filters?.incidentId !== undefined) params = params.set('incidentId', filters.incidentId);
    return this.http.get<Dispatch[]>(`${this.base}/dispatches`, { params });
  }

  getDispatch(id: number): Observable<Dispatch> {
    return this.http.get<Dispatch>(`${this.base}/dispatches/${id}`);
  }

  getCurrentForParamedic(ambulanceId?: number | null, paramedicUserId?: string | null): Observable<Dispatch> {
    let params = new HttpParams();
    if (ambulanceId !== null && ambulanceId !== undefined) params = params.set('ambulanceId', ambulanceId);
    if (paramedicUserId && paramedicUserId.trim()) params = params.set('paramedicUserId', paramedicUserId.trim());
    return this.http.get<Dispatch>(`${this.base}/dispatches/current`, { params });
  }

  getDispatchesByPatient(patientId: number): Observable<Dispatch[]> {
    return this.http.get<Dispatch[]>(`${this.base}/dispatches/patient/${patientId}`);
  }

  getStats(): Observable<DispatchStats> {
    return this.http.get<DispatchStats>(`${this.base}/dispatches/stats`);
  }

  autoDispatch(request: AutoDispatchRequest): Observable<Dispatch> {
    return this.http.post<Dispatch>(`${this.base}/dispatches/auto`, request);
  }

  manualDispatch(request: ManualDispatchRequest): Observable<Dispatch> {
    return this.http.post<Dispatch>(`${this.base}/dispatches`, request);
  }

  updateDispatchStatus(id: number, status: DispatchStatus): Observable<Dispatch> {
    return this.http.patch<Dispatch>(`${this.base}/dispatches/${id}/status`, { status });
  }

  reassignAmbulance(id: number, newAmbulanceId: number): Observable<Dispatch> {
    return this.http.patch<Dispatch>(`${this.base}/dispatches/${id}/reassign/${newAmbulanceId}`, {});
  }

  cancelDispatch(id: number, reason: string): Observable<Dispatch> {
    return this.http.post<Dispatch>(`${this.base}/dispatches/${id}/cancel`, { reason });
  }
}
