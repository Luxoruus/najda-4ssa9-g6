import { inject, Injectable } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';

import { NajdaNotification, NotificationFilter } from './notification.models';

/** Appels REST au Notification Service, via l'API Gateway (proxy.conf.json) */
@Injectable({ providedIn: 'root' })
export class NotificationApi {
  private readonly http = inject(HttpClient);
  private readonly base = '/api/v1/notifications';

  list(filter: NotificationFilter = {}): Observable<NajdaNotification[]> {
    let params = new HttpParams();
    if (filter.patientId) {
      params = params.set('patientId', filter.patientId);
    }
    if (filter.recipientRole) {
      params = params.set('recipientRole', filter.recipientRole);
    }
    if (filter.unreadOnly) {
      params = params.set('unreadOnly', true);
    }
    return this.http.get<NajdaNotification[]>(this.base, { params });
  }

  byIncident(incidentId: number): Observable<NajdaNotification[]> {
    return this.http.get<NajdaNotification[]>(`${this.base}/incident/${incidentId}`);
  }

  markAsRead(id: string): Observable<NajdaNotification> {
    return this.http.patch<NajdaNotification>(`${this.base}/${id}/read`, {});
  }
}
