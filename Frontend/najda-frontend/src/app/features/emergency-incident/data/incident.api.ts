import { inject, Injectable } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { map, Observable } from 'rxjs';

import {
  Alert, AlertStatus, AvailableAmbulance, CreateIncidentRequest, DispatchMission, Incident, IncidentStatus, Priority,
  StatusHistory,
} from './incident.models';

/**
 * Appels REST à l'Emergency (Incident) Service, via l'API Gateway (proxy.conf.json).
 * La mission du Dispatch Service est lue aussi ici pour afficher l'ambulance et l'hôpital de l'incident.
 */
@Injectable({ providedIn: 'root' })
export class IncidentApi {
  private readonly http = inject(HttpClient);
  private readonly base = '/api/v1';

  // --- Incidents ---
  getIncidents(status?: IncidentStatus): Observable<Incident[]> {
    const params = status ? new HttpParams().set('status', status) : undefined;
    return this.http.get<Incident[]>(`${this.base}/incidents`, { params });
  }

  getIncident(id: number): Observable<Incident> {
    return this.http.get<Incident>(`${this.base}/incidents/${id}`);
  }

  getHistory(id: number): Observable<StatusHistory[]> {
    return this.http.get<StatusHistory[]>(`${this.base}/incidents/${id}/history`);
  }

  createIncident(request: CreateIncidentRequest): Observable<Incident> {
    return this.http.post<Incident>(`${this.base}/incidents`, request);
  }

  changePriority(id: number, priority: Priority): Observable<Incident> {
    return this.http.patch<Incident>(`${this.base}/incidents/${id}/priority`, { priority });
  }

  cancel(id: number, reason: string): Observable<Incident> {
    return this.http.post<Incident>(`${this.base}/incidents/${id}/cancel`, { reason });
  }

  close(id: number, reason: string): Observable<Incident> {
    return this.http.post<Incident>(`${this.base}/incidents/${id}/close`, { reason });
  }

  // --- Alertes (fenêtre de 30 secondes avant création de l'incident) ---
  getAlerts(status?: AlertStatus): Observable<Alert[]> {
    const params = status ? new HttpParams().set('status', status) : undefined;
    return this.http.get<Alert[]>(`${this.base}/alerts`, { params });
  }

  confirmAlert(id: number): Observable<Alert> {
    return this.http.post<Alert>(`${this.base}/alerts/${id}/confirm`, {});
  }

  cancelAlert(id: number): Observable<Alert> {
    return this.http.post<Alert>(`${this.base}/alerts/${id}/cancel`, {});
  }

  // --- Dispatch Service : ambulances disponibles et affectation manuelle ---
  getAvailableAmbulances(): Observable<AvailableAmbulance[]> {
    const params = new HttpParams().set('status', 'AVAILABLE');
    return this.http.get<AvailableAmbulance[]>(`${this.base}/ambulances`, { params });
  }

  /**
   * Affectation manuelle (POST /api/v1/dispatches du Dispatch Service).
   * Le Dispatch publie ensuite AmbulanceAssigned : l'incident passe en DISPATCHED de lui-même.
   */
  assignAmbulance(incident: Incident, ambulanceId: number): Observable<unknown> {
    return this.http.post(`${this.base}/dispatches`, {
      patientId: incident.patientId,
      incidentId: incident.id,
      ambulanceId,
      pickupLat: incident.latitude,
      pickupLng: incident.longitude,
      // le Dispatch ne connaît que MEDIUM, HIGH et CRITICAL
      severity: incident.priority === 'LOW' ? 'MEDIUM' : incident.priority,
    });
  }

  // --- Mission du Dispatch Service liée à l'incident ---
  getDispatch(patientId: number, incidentId: number): Observable<DispatchMission | null> {
    const params = new HttpParams().set('patientId', patientId);
    return this.http
      .get<DispatchMission[]>(`${this.base}/dispatches`, { params })
      .pipe(map((missions) => missions.find((m) => m.incidentId === incidentId) ?? null));
  }
}
