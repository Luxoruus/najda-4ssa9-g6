import { DestroyRef, inject, Injectable, signal } from '@angular/core';
import { HttpErrorResponse } from '@angular/common/http';
import { takeUntilDestroyed, toSignal } from '@angular/core/rxjs-interop';
import {
  catchError, from, interval, map, mergeMap, Observable, of, Subject, switchMap, tap, timer, toArray,
  Subscription as RxSubscription,
} from 'rxjs';

import { LiveTrackingWsService } from './live-tracking-ws.service';
import { TrackingApi } from './tracking.api';
import { AmbulanceLocation, ConnectionStatus, TUNIS_CENTER } from './tracking.models';
import { applyLocation, applyMessage, Fleet, matches, Subscription } from './tracking.state';

/** Relecture REST périodique : l'arrêt d'une mission ou d'une simulation n'envoie aucun message */
const RESYNC_MS = 30_000;
/** Assez large pour couvrir tout le pays autour de Tunis */
const FLEET_RADIUS_M = 1_000_000;
/** Maximum accepté par le service */
const FLEET_LIMIT = 50;

/**
 * Données temps réel d'une page (déclarer dans `providers` du composant) :
 * instantané REST au démarrage, puis WebSocket, avec relecture après reconnexion et toutes les 30 s.
 */
@Injectable()
export class TrackingStore {
  private readonly api = inject(TrackingApi);
  private readonly ws = inject(LiveTrackingWsService);

  private readonly _fleet = signal<Fleet>(new Map());
  private readonly _connection = signal<ConnectionStatus>('CONNECTING');
  private readonly _loaded = signal(false);
  private readonly _unreachable = signal(false);

  readonly fleet = this._fleet.asReadonly();
  readonly connection = this._connection.asReadonly();
  /** true après le premier instantané REST */
  readonly loaded = this._loaded.asReadonly();
  readonly unreachable = this._unreachable.asReadonly();
  /** Horloge des comptes à rebours */
  readonly now = toSignal(interval(1000).pipe(map(() => Date.now())), { initialValue: Date.now() });

  private readonly resync$ = new Subject<void>();
  private live: RxSubscription[] = [];

  constructor() {
    inject(DestroyRef).onDestroy(() => this.close());
  }

  connect(subscription: Subscription | null): void {
    this.close();
    this._fleet.set(new Map());
    this._connection.set('CONNECTING');
    this._loaded.set(false);
    this._unreachable.set(false);
    if (!subscription) {
      return;
    }

    const load = this.resync$
      .pipe(switchMap(() => this.snapshot(subscription)))
      .subscribe();
    const periodic = timer(0, RESYNC_MS).subscribe(() => this.resync$.next());

    let dropped = false;
    const channel = subscription.kind === 'all' ? 'all' : subscription.id;
    const stream = this.ws.watch(channel).subscribe((event) => {
      if (event.kind === 'status') {
        this._connection.set(event.status);
        if (event.status === 'RECONNECTING') {
          dropped = true;
        } else if (event.status === 'CONNECTED' && dropped) {
          dropped = false;
          this.resync();
        }
      } else if (matches(subscription, event.message)) {
        this._fleet.update((fleet) => applyMessage(fleet, event.message, Date.now()));
      }
    });
    this.live = [load, periodic, stream];
  }

  /** Applique tout de suite la réponse d'un envoi de position, sans attendre la relecture */
  apply(location: AmbulanceLocation, requestedAt: number): void {
    this._fleet.update((fleet) => applyLocation(fleet, location, requestedAt, Date.now()));
  }

  resync(): void {
    this.resync$.next();
  }

  private close(): void {
    this.live.forEach((s) => s.unsubscribe());
    this.live = [];
  }

  private snapshot(subscription: Subscription): Observable<unknown> {
    const requestedAt = Date.now();
    return this.idsToRead(subscription).pipe(
      switchMap((ids) => from(ids).pipe(mergeMap((id) => this.read(id), 6), toArray())),
      tap((locations) => {
        const now = Date.now();
        this._fleet.update((fleet) => locations.reduce(
          (acc, dto) => (dto ? applyLocation(acc, dto, requestedAt, now) : acc), fleet));
        this._loaded.set(true);
        this._unreachable.set(false);
      }),
      catchError(() => {
        this._loaded.set(true);
        this._unreachable.set(true);
        return of(null);
      }),
    );
  }

  private idsToRead(subscription: Subscription): Observable<string[]> {
    if (subscription.kind === 'ambulance') {
      return of([subscription.id]);
    }
    const known = [...this._fleet().values()];
    if (subscription.kind === 'incident') {
      const assigned = known.filter((a) => a.incidentId === subscription.id).map((a) => a.id);
      if (assigned.length) {
        return of(assigned);
      }
    }
    // il n'y a pas de recherche par incident : on parcourt la flotte
    return this.api.nearest(TUNIS_CENTER, FLEET_RADIUS_M, FLEET_LIMIT).pipe(
      map((nearest) => [...new Set([...nearest.map((n) => n.ambulanceId), ...known.map((a) => a.id)])]),
    );
  }

  /** null quand l'ambulance n'a pas encore de suivi (404) */
  private read(id: string): Observable<AmbulanceLocation | null> {
    return this.api.getLocation(id).pipe(
      catchError((error: HttpErrorResponse) => {
        if (error.status === 404) {
          return of(null);
        }
        throw error;
      }),
    );
  }
}
