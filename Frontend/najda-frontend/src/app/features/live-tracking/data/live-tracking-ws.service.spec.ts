import { TestBed } from '@angular/core/testing';

import {
  backoffDelay, ChannelEvent, LiveTrackingWsService, PING_INTERVAL_MS, PONG_TIMEOUT_MS, trackingSocketUrl,
  WEB_SOCKET_FACTORY,
} from './live-tracking-ws.service';

class FakeSocket {
  static all: FakeSocket[] = [];
  onopen: (() => void) | null = null;
  onmessage: ((event: { data: unknown }) => void) | null = null;
  onclose: (() => void) | null = null;
  readonly sent: string[] = [];
  closed = false;

  constructor(readonly url: string) {
    FakeSocket.all.push(this);
  }
  send(data: string): void {
    this.sent.push(data);
  }
  close(): void {
    this.closed = true;
  }
}

describe('LiveTrackingWsService', () => {
  const events: ChannelEvent[] = [];
  const statuses = () => events.flatMap((e) => (e.kind === 'status' ? [e.status] : []));
  const messages = () => events.flatMap((e) => (e.kind === 'message' ? [e.message] : []));
  const socket = () => FakeSocket.all[FakeSocket.all.length - 1];

  function subscribe(channel = '1') {
    return TestBed.inject(LiveTrackingWsService).watch(channel).subscribe((e) => events.push(e));
  }

  beforeEach(() => {
    vi.useFakeTimers();
    vi.spyOn(Math, 'random').mockReturnValue(0.5);
    events.length = 0;
    FakeSocket.all = [];
    TestBed.configureTestingModule({
      providers: [{ provide: WEB_SOCKET_FACTORY, useValue: (url: string) => new FakeSocket(url) }],
    });
  });

  afterEach(() => {
    vi.useRealTimers();
    vi.restoreAllMocks();
  });

  it('builds a URL relative to the page, secure when the page is', () => {
    expect(trackingSocketUrl('all', { protocol: 'http:', host: 'localhost:4200' }))
      .toBe('ws://localhost:4200/ws/v1/tracking/live/all');
    expect(trackingSocketUrl('a/b', { protocol: 'https:', host: 'najda.tn' }))
      .toBe('wss://najda.tn/ws/v1/tracking/live/a%2Fb');
  });

  it('grows the backoff up to 30 seconds', () => {
    expect([0, 1, 2, 10].map((attempt) => backoffDelay(attempt, 0.5))).toEqual([1000, 2000, 4000, 30_000]);
  });

  it('reports the connection and parses JSON messages only', () => {
    subscribe();
    socket().onopen!();
    socket().onmessage!({ data: 'PONG' });
    socket().onmessage!({ data: '{broken' });
    socket().onmessage!({ data: '{"messageType":"ARRIVED","entityId":"1"}' });

    expect(statuses()).toEqual(['CONNECTING', 'CONNECTED']);
    expect(messages()).toEqual([{ messageType: 'ARRIVED', entityId: '1' }]);
  });

  it('pings and keeps the socket when it answers', () => {
    subscribe();
    socket().onopen!();
    vi.advanceTimersByTime(PING_INTERVAL_MS);
    expect(socket().sent).toEqual(['PING']);

    socket().onmessage!({ data: 'PONG' });
    vi.advanceTimersByTime(PONG_TIMEOUT_MS);
    expect(FakeSocket.all.length).toBe(1);
    expect(socket().closed).toBe(false);
  });

  it('replaces a silent socket', () => {
    subscribe();
    const first = socket();
    first.onopen!();
    vi.advanceTimersByTime(PING_INTERVAL_MS + PONG_TIMEOUT_MS);

    expect(first.closed).toBe(true);
    expect(statuses().at(-1)).toBe('RECONNECTING');
    vi.advanceTimersByTime(1000);
    expect(FakeSocket.all.length).toBe(2);
  });

  it('reconnects with a growing delay, reset after a successful connection', () => {
    subscribe();
    socket().onclose!();
    vi.advanceTimersByTime(999);
    expect(FakeSocket.all.length).toBe(1);
    vi.advanceTimersByTime(1);
    expect(FakeSocket.all.length).toBe(2);

    socket().onclose!();
    vi.advanceTimersByTime(1999);
    expect(FakeSocket.all.length).toBe(2);
    vi.advanceTimersByTime(1);
    expect(FakeSocket.all.length).toBe(3);

    socket().onopen!();
    socket().onclose!();
    vi.advanceTimersByTime(1000);
    expect(FakeSocket.all.length).toBe(4);
  });

  it('closes the socket and stops every timer on unsubscribe', () => {
    const subscription = subscribe();
    socket().onopen!();
    subscription.unsubscribe();

    expect(socket().closed).toBe(true);
    expect(socket().onclose).toBeNull();
    expect(vi.getTimerCount()).toBe(0);
  });

  it('cancels a pending reconnection on unsubscribe', () => {
    const subscription = subscribe();
    socket().onclose!();
    subscription.unsubscribe();
    vi.advanceTimersByTime(60_000);

    expect(FakeSocket.all.length).toBe(1);
  });
});
