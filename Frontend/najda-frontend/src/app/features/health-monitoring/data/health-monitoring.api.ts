import { inject, Injectable } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';

import {
  Anomaly, Device, DeviceRequest, Measurement, SimulationScenario, SimulationStatus, ThresholdRequest, VitalThreshold,
} from './health-monitoring.models';

/**
 * Appels REST au Health Monitoring Service.
 * Les URL sont relatives : en développement, proxy.conf.json les redirige vers le service (port 8082) ;
 * plus tard, il suffira de pointer le proxy vers l'API Gateway (port 8080).
 */
@Injectable({ providedIn: 'root' })
export class HealthMonitoringApi {
  private readonly http = inject(HttpClient);
  private readonly base = '/api/v1';

  // --- Appareils ---
  getDevices(patientId?: number): Observable<Device[]> {
    const params = patientId ? new HttpParams().set('patientId', patientId) : undefined;
    return this.http.get<Device[]>(`${this.base}/devices`, { params });
  }

  createDevice(request: DeviceRequest): Observable<Device> {
    return this.http.post<Device>(`${this.base}/devices`, request);
  }

  setDeviceActive(id: string, active: boolean): Observable<Device> {
    return this.http.patch<Device>(`${this.base}/devices/${id}/status`, { active });
  }

  deleteDevice(id: string): Observable<void> {
    return this.http.delete<void>(`${this.base}/devices/${id}`);
  }

  // --- Mesures ---
  getMeasurements(patientId: number, from?: Date): Observable<Measurement[]> {
    let params = new HttpParams().set('patientId', patientId);
    if (from) {
      params = params.set('from', from.toISOString());
    }
    return this.http.get<Measurement[]>(`${this.base}/measurements`, { params });
  }

  // --- Seuils ---
  getThresholds(patientId: number): Observable<VitalThreshold> {
    return this.http.get<VitalThreshold>(`${this.base}/thresholds/${patientId}`);
  }

  saveThresholds(patientId: number, request: ThresholdRequest): Observable<VitalThreshold> {
    return this.http.put<VitalThreshold>(`${this.base}/thresholds/${patientId}`, request);
  }

  deleteThresholds(patientId: number): Observable<void> {
    return this.http.delete<void>(`${this.base}/thresholds/${patientId}`);
  }

  // --- Anomalies et SOS ---
  getAnomalies(patientId?: number): Observable<Anomaly[]> {
    const params = patientId ? new HttpParams().set('patientId', patientId) : undefined;
    return this.http.get<Anomaly[]>(`${this.base}/anomalies`, { params });
  }

  getAnomaly(id: string): Observable<Anomaly> {
    return this.http.get<Anomaly>(`${this.base}/anomalies/${id}`);
  }

  triggerSos(deviceId: string): Observable<Anomaly> {
    return this.http.post<Anomaly>(`${this.base}/sos`, { deviceId });
  }

  // --- Simulateur de montre ---
  getSimulations(): Observable<SimulationStatus[]> {
    return this.http.get<SimulationStatus[]>(`${this.base}/simulator`);
  }

  startSimulation(deviceId: string, scenario: SimulationScenario): Observable<SimulationStatus> {
    return this.http.post<SimulationStatus>(`${this.base}/simulator/start`, { deviceId, scenario });
  }

  stopSimulation(deviceId: string): Observable<void> {
    return this.http.post<void>(`${this.base}/simulator/stop/${deviceId}`, {});
  }
}
