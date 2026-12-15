import { Component, computed, inject, input, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { RouterLink } from '@angular/router';
import { toObservable, toSignal } from '@angular/core/rxjs-interop';
import { catchError, combineLatest, merge, of, startWith, Subject, switchMap, timer } from 'rxjs';
import { MatCardModule } from '@angular/material/card';
import { MatTableModule } from '@angular/material/table';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatSelectModule } from '@angular/material/select';
import { MatSlideToggleModule } from '@angular/material/slide-toggle';
import { MatTooltipModule } from '@angular/material/tooltip';

import { NotificationApi } from '../data/notification.api';
import {
  CHANNEL_ICONS, CHANNEL_LABELS, DELIVERY_LABELS, NajdaNotification, RecipientRole, ROLE_LABELS,
} from '../data/notification.models';
import { PatientContextService } from '../../../core/services/patient-context.service';
import { NotificationService } from '../../../core/services/notification.service';

/**
 * Notifications envoyées par le Notification Service.
 * Une seule page pour deux espaces (valeurs passées par la route) :
 *  - opérateur : toutes les notifications, filtre par destinataire, lien vers l'incident ;
 *  - famille : messages reçus pour le patient choisi dans la barre du haut.
 */
@Component({
  selector: 'app-notifications',
  imports: [
    DatePipe, RouterLink, MatCardModule, MatTableModule, MatButtonModule, MatIconModule, MatFormFieldModule,
    MatSelectModule, MatSlideToggleModule, MatTooltipModule,
  ],
  template: `
    <div class="page">
      <div class="page-header">
        <div>
          <h1>{{ heading() }}</h1>
          <p>{{ subtitle() }} · mise à jour toutes les 5 secondes</p>
        </div>
        <div class="filters">
          @if (!familyView()) {
            <mat-form-field appearance="outline" subscriptSizing="dynamic" class="role-filter">
              <mat-label>Destinataire</mat-label>
              <mat-select [value]="roleFilter()" (selectionChange)="roleFilter.set($event.value)">
                <mat-option [value]="null">Tous</mat-option>
                @for (r of roles; track r) {
                  <mat-option [value]="r">{{ roleLabels[r] }}</mat-option>
                }
              </mat-select>
            </mat-form-field>
          }
          <mat-slide-toggle [checked]="unreadOnly()" (change)="unreadOnly.set($event.checked)">
            Non lues seulement
          </mat-slide-toggle>
        </div>
      </div>

      <mat-card appearance="outlined">
        @if (notifications() === null) {
          <p class="empty-state">Le service Notification est injoignable.</p>
        } @else {
          <table mat-table [dataSource]="notifications() ?? []">
            <ng-container matColumnDef="createdAt">
              <th mat-header-cell *matHeaderCellDef>Date</th>
              <td mat-cell *matCellDef="let n">{{ n.createdAt | date: 'dd/MM HH:mm:ss' }}</td>
            </ng-container>
            <ng-container matColumnDef="role">
              <th mat-header-cell *matHeaderCellDef>Destinataire</th>
              <td mat-cell *matCellDef="let n">{{ roleLabels[n.recipientRole] }}</td>
            </ng-container>
            <ng-container matColumnDef="channel">
              <th mat-header-cell *matHeaderCellDef>Canal</th>
              <td mat-cell *matCellDef="let n">
                <span class="channel"><mat-icon>{{ channelIcons[n.channel] }}</mat-icon>{{ channelLabels[n.channel] }}</span>
              </td>
            </ng-container>
            <ng-container matColumnDef="message">
              <th mat-header-cell *matHeaderCellDef>Message</th>
              <td mat-cell *matCellDef="let n" [class.unread]="!n.read">
                <strong>{{ n.title }}</strong>
                <span class="message">{{ n.message }}</span>
              </td>
            </ng-container>
            <ng-container matColumnDef="incident">
              <th mat-header-cell *matHeaderCellDef>Incident</th>
              <td mat-cell *matCellDef="let n">
                @if (n.incidentId) {
                  <a [routerLink]="['/operateur/incidents', n.incidentId]">#{{ n.incidentId }}</a>
                } @else { — }
              </td>
            </ng-container>
            <ng-container matColumnDef="status">
              <th mat-header-cell *matHeaderCellDef>Envoi</th>
              <td mat-cell *matCellDef="let n">
                <span class="delivery" [class]="n.status" [matTooltip]="n.lastError ?? ''">
                  {{ deliveryLabels[n.status] }}
                </span>
              </td>
            </ng-container>
            <ng-container matColumnDef="read">
              <th mat-header-cell *matHeaderCellDef></th>
              <td mat-cell *matCellDef="let n">
                @if (n.read) {
                  <mat-icon class="read" matTooltip="Lue">done_all</mat-icon>
                } @else {
                  <button mat-icon-button matTooltip="Marquer comme lue" (click)="markAsRead(n)">
                    <mat-icon>mark_email_read</mat-icon>
                  </button>
                }
              </td>
            </ng-container>

            <tr mat-header-row *matHeaderRowDef="columns()"></tr>
            <tr mat-row *matRowDef="let row; columns: columns()"></tr>
            <tr class="mat-row" *matNoDataRow>
              <td class="empty-state" [attr.colspan]="columns().length">Aucune notification</td>
            </tr>
          </table>
        }
      </mat-card>
    </div>
  `,
  styles: `
    .filters { display: flex; align-items: center; gap: 16px; flex-wrap: wrap; }
    .role-filter {
      width: 180px;
      --mat-form-field-container-height: 40px;
      --mat-form-field-container-vertical-padding: 8px;
    }
    .channel { display: inline-flex; align-items: center; gap: 6px; white-space: nowrap; }
    .channel mat-icon { font-size: 20px; width: 20px; height: 20px; color: var(--najda-muted); }
    .message { display: block; color: var(--najda-muted); font-size: 13px; }
    .unread strong { color: var(--najda-danger); }
    .read { color: var(--najda-ok); }
    .delivery { display: inline-block; padding: 2px 10px; border-radius: 12px; font-size: 12px; font-weight: 500; }
    .SENT { background: #e3f1e3; color: #1b5e20; }
    .PENDING, .RETRYING { background: #fff4c2; color: #6b5300; }
    .FAILED { background: #fde0e0; color: #8e1b1b; }
  `,
})
export class Notifications {
  private readonly api = inject(NotificationApi);
  private readonly notify = inject(NotificationService);
  private readonly patientId = inject(PatientContextService).patientId;

  // valeurs fournies par la route (data) grâce à withComponentInputBinding
  readonly heading = input('Notifications envoyées');
  readonly subtitle = input('Messages envoyés à la famille, aux équipes et aux hôpitaux');
  readonly familyView = input(false);

  protected readonly roleLabels: Record<string, string> = ROLE_LABELS;
  protected readonly channelLabels: Record<string, string> = CHANNEL_LABELS;
  protected readonly channelIcons: Record<string, string> = CHANNEL_ICONS;
  protected readonly deliveryLabels: Record<string, string> = DELIVERY_LABELS;
  protected readonly roles = Object.keys(ROLE_LABELS) as RecipientRole[];

  protected readonly roleFilter = signal<RecipientRole | null>(null);
  protected readonly unreadOnly = signal(false);
  private readonly reload$ = new Subject<void>();

  protected readonly columns = computed(() => this.familyView()
    ? ['createdAt', 'channel', 'message', 'read']
    : ['createdAt', 'role', 'channel', 'message', 'incident', 'status', 'read']);

  protected readonly notifications = toSignal(
    combineLatest([
      toObservable(this.familyView), toObservable(this.patientId), toObservable(this.roleFilter),
      toObservable(this.unreadOnly), merge(timer(0, 5000), this.reload$.pipe(startWith(null))),
    ]).pipe(
      switchMap(([family, patientId, role, unreadOnly]) =>
        this.api.list(family
          ? { patientId, recipientRole: 'FAMILY', unreadOnly }
          : { recipientRole: role ?? undefined, unreadOnly },
        ).pipe(catchError(() => of(null)))),
    ),
  );

  protected markAsRead(n: NajdaNotification): void {
    this.api.markAsRead(n.id).subscribe({
      next: () => this.reload$.next(),
      error: (err) => this.notify.error(err),
    });
  }
}
