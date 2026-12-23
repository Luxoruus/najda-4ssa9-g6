import { inject, Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';

import {
  ArrivalStatus, BedAvailability, BedUpdateRequest, EmergencyArrival, Equipment, EquipmentStatus, Hospital,
} from './hospital.models';

/** Client REST pour Hospital Service (URL relatives : le proxy envoie /api vers l'API Gateway) */
@Injectable({ providedIn: 'root' })
export class HospitalApi {
  private readonly http = inject(HttpClient);
  private readonly base = '/api/hospitals';

  listHospitals(): Observable<Hospital[]> {
    return this.http.get<Hospital[]>(this.base);
  }

  /** Arrivées de l'hôpital, déjà triées par ETA croissante par le service */
  listArrivals(hospitalId: number): Observable<EmergencyArrival[]> {
    return this.http.get<EmergencyArrival[]>(`${this.base}/${hospitalId}/arrivals`);
  }

  updateArrivalStatus(hospitalId: number, arrivalId: number, status: ArrivalStatus): Observable<EmergencyArrival> {
    return this.http.patch<EmergencyArrival>(`${this.base}/${hospitalId}/arrivals/${arrivalId}/status`, { status });
  }

  /** Lits de l'hôpital, une ligne par spécialité */
  listBeds(hospitalId: number): Observable<BedAvailability[]> {
    return this.http.get<BedAvailability[]>(`${this.base}/${hospitalId}/beds`);
  }

  updateBeds(hospitalId: number, request: BedUpdateRequest): Observable<BedAvailability> {
    return this.http.patch<BedAvailability>(`${this.base}/${hospitalId}/beds`, request);
  }

  listEquipment(hospitalId: number): Observable<Equipment[]> {
    return this.http.get<Equipment[]>(`${this.base}/${hospitalId}/equipment`);
  }

  updateEquipmentStatus(hospitalId: number, equipmentId: number, status: EquipmentStatus): Observable<Equipment> {
    return this.http.patch<Equipment>(`${this.base}/${hospitalId}/equipment/${equipmentId}`, { status });
  }
}
