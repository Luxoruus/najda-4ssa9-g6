import { inject, Injectable, InjectionToken } from '@angular/core';
import { Observable, Subscriber } from 'rxjs';

import { ConnectionStatus, TrackingMessage } from './tracking.models';

export type ChannelEvent =
  | { kind: 'status'; status: ConnectionStatus }
  | { kind: 'message'; message: TrackingMessage };

/** Création du WebSocket natif, remplaçable dans les tests */
export const WEB_SOCKET_FACTORY = new InjectionToken<(url: string) => WebSocket>('WEB_SOCKET_FACTORY', {
  providedIn: 'root',
  factory: () => (url: string) => new WebSocket(url),
});

export const PING_INTERVAL_MS = 25_000;
export const PONG_TIMEOUT_MS = 10_000;
export const MAX_BACKOFF_MS = 30_000;

/** URL relative à la page : le proxy (service seul ou Gateway) fait suivre /ws */
export function trackingSocketUrl(channel: string, location: Pick<Location, 'protocol' | 'host'>): string {
  const scheme = location.protocol === 'https:' ? 'wss' : 'ws';
  return `${scheme}://${location.host}/ws/v1/tracking/live/${encodeURIComponent(channel)}`;
}

/** 1 s, 2 s, 4 s… jusqu'à 30 s, avec ±20 % pour que les clients ne reviennent pas tous ensemble */
export function backoffDelay(attempt: number, random = Math.random()): number {
  return Math.min(MAX_BACKOFF_MS, Math.round(1000 * 2 ** attempt * (0.8 + random * 0.4)));
}

/**
 * Flux temps réel d'un canal (id d'ambulance, d'incident ou « all »).
 * Se reconnecte tout seul et vérifie la connexion par PING / PONG ;
 * se désabonner ferme la socket et annule les minuteries.
 */
@Injectable({ providedIn: 'root' })
export class LiveTrackingWsService {
  private readonly createSocket = inject(WEB_SOCKET_FACTORY);

  watch(channel: string): Observable<ChannelEvent> {
    return new Observable((subscriber: Subscriber<ChannelEvent>) => {
      let socket: WebSocket | null = null;
      let attempt = 0;
      let retryTimer: ReturnType<typeof setTimeout> | undefined;
      let pingTimer: ReturnType<typeof setInterval> | undefined;
      let pongTimer: ReturnType<typeof setTimeout> | undefined;

      const status = (value: ConnectionStatus) => subscriber.next({ kind: 'status', status: value });

      const release = () => {
        clearInterval(pingTimer);
        clearTimeout(pongTimer);
        pongTimer = undefined;
        if (socket) {
          socket.onopen = socket.onmessage = socket.onclose = null;
          socket.close();
          socket = null;
        }
      };

      const reconnect = () => {
        release();
        status('RECONNECTING');
        clearTimeout(retryTimer);
        retryTimer = setTimeout(connect, backoffDelay(attempt++));
      };

      const ping = () => {
        socket?.send('PING');
        // socket muette (réseau coupé) : on n'attend pas que le navigateur s'en aperçoive
        pongTimer ??= setTimeout(reconnect, PONG_TIMEOUT_MS);
      };

      const connect = () => {
        try {
          socket = this.createSocket(trackingSocketUrl(channel, window.location));
        } catch {
          reconnect();
          return;
        }
        socket.onopen = () => {
          attempt = 0;
          status('CONNECTED');
          pingTimer = setInterval(ping, PING_INTERVAL_MS);
        };
        socket.onmessage = (event: MessageEvent) => {
          clearTimeout(pongTimer);
          pongTimer = undefined;
          const message = parseMessage(event.data);
          if (message) {
            subscriber.next({ kind: 'message', message });
          }
        };
        socket.onclose = reconnect;
      };

      status('CONNECTING');
      connect();

      return () => {
        clearTimeout(retryTimer);
        release();
      };
    });
  }
}

/** null pour PONG (texte simple) et pour tout ce qui n'est pas un message de suivi */
function parseMessage(data: unknown): TrackingMessage | null {
  if (typeof data !== 'string' || !data.startsWith('{')) {
    return null;
  }
  try {
    const message = JSON.parse(data) as TrackingMessage;
    return typeof message.messageType === 'string' ? message : null;
  } catch {
    return null;
  }
}
