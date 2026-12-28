/** Rendu des deux pages avec un service simulé : repère les erreurs de câblage, d'injection ou de Leaflet */
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { provideRouter, Router } from '@angular/router';

import { WEB_SOCKET_FACTORY } from '../data/live-tracking-ws.service';
import { LiveTracker } from './live-tracker';
import { OperatorSupervision } from './operator-supervision';

class FakeSocket {
  static last: FakeSocket;
  onopen: (() => void) | null = null;
  onmessage: ((event: { data: string }) => void) | null = null;
  onclose: (() => void) | null = null;
  closed = false;

  constructor(readonly url: string) {
    FakeSocket.last = this;
  }
  send(): void {}
  close(): void {
    this.closed = true;
  }
}

const location = {
  ambulanceId: '1', latitude: 36.808856, longitude: 10.159733, speed: 15, heading: 90, destinationId: null,
  activeIncidentId: '3', activeDispatchId: null, estimatedEtaSeconds: 245, trackingActive: true,
  lastUpdatedAt: '2026-12-26T10:00:00Z', targetType: 'PATIENT', destinationLatitude: 36.799999,
  destinationLongitude: 10.185, arrivalNotified: false,
};

const LOCATION_URL = '/api/v1/tracking/ambulances/1/location';
const ROUTE_URL = '/api/v1/tracking/routes/calculate';
const route = {
  pathPoints: [{ latitude: 36.808856, longitude: 10.159733 }, { latitude: 36.799999, longitude: 10.185 }],
};

describe('live tracking pages', () => {
  let http: HttpTestingController;

  beforeEach(() => {
    // jsdom n'a ni ResizeObserver ni mise en page
    vi.stubGlobal('ResizeObserver', class { observe() {} unobserve() {} disconnect() {} });
    vi.spyOn(HTMLElement.prototype, 'clientWidth', 'get').mockReturnValue(800);
    vi.spyOn(HTMLElement.prototype, 'clientHeight', 'get').mockReturnValue(600);
    TestBed.configureTestingModule({
      providers: [
        provideRouter([]), provideHttpClient(), provideHttpClientTesting(),
        { provide: WEB_SOCKET_FACTORY, useValue: (url: string) => new FakeSocket(url) },
      ],
    });
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    vi.unstubAllGlobals();
    vi.restoreAllMocks();
  });

  async function settle(fixture: ComponentFixture<unknown>): Promise<void> {
    await new Promise((resolve) => setTimeout(resolve, 5));
    await fixture.whenStable();
  }

  const text = (fixture: ComponentFixture<unknown>) =>
    (fixture.nativeElement as HTMLElement).textContent!.replace(/\s+/g, ' ');

  it('operator page loads the fleet, draws it and applies live messages', async () => {
    const fixture = TestBed.createComponent(OperatorSupervision);
    const element = fixture.nativeElement as HTMLElement;
    await settle(fixture);

    expect(FakeSocket.last.url).toContain('/ws/v1/tracking/live/all');
    http.expectOne((r) => r.url === '/api/v1/tracking/ambulances/nearest').flush([{ ambulanceId: '1' }]);
    await settle(fixture);
    http.expectOne(LOCATION_URL).flush(location);
    await settle(fixture);

    expect(element.querySelectorAll('.lt-amb').length).toBe(1);
    expect(text(fixture)).toContain('1En mission');

    element.querySelector<HTMLElement>('.leaflet-marker-icon')!.click();
    await settle(fixture);
    http.expectOne(ROUTE_URL).flush(route);
    await settle(fixture);

    expect(text(fixture)).toContain('Vers le patient');
    expect(text(fixture)).toContain('54 km/h');
    expect(element.querySelector('path.lt-route')).not.toBeNull();

    FakeSocket.last.onopen!();
    FakeSocket.last.onmessage!({ data: JSON.stringify({
      ...location, messageType: 'ARRIVED', entityType: 'AMBULANCE', entityId: '1', incidentId: '3',
      dispatchId: null, arrived: true, arrivalNotified: true, estimatedEtaSeconds: 0,
      occurredAt: '2026-12-26T10:05:00Z',
    }) });
    await settle(fixture);

    expect(text(fixture)).toContain('Arrivée auprès du patient');
    expect(element.querySelector('.lt-amb')!.classList).toContain('lt-arrived');
    expect(text(fixture)).toContain('Connecté');

    const socket = FakeSocket.last;
    fixture.destroy();
    expect(socket.closed).toBe(true);
  });

  async function push(fixture: ComponentFixture<unknown>, message: object): Promise<void> {
    FakeSocket.last.onmessage!({ data: JSON.stringify(message) });
    await settle(fixture);
  }

  const newLeg = {
    messageType: 'ETA_UPDATED', entityType: 'AMBULANCE', entityId: '1', incidentId: '3', dispatchId: '7',
    latitude: 36.808856, longitude: 10.159733, speed: 0, heading: 0, estimatedEtaSeconds: 245, arrived: false,
    targetType: 'PATIENT', destinationLatitude: 36.799999, destinationLongitude: 10.185, arrivalNotified: false,
  };

  it('operator page selects a mission starting a leg, and respects « Fermer »', async () => {
    const fixture = TestBed.createComponent(OperatorSupervision);
    const element = fixture.nativeElement as HTMLElement;
    await settle(fixture);
    http.expectOne((r) => r.url === '/api/v1/tracking/ambulances/nearest').flush([]);
    await settle(fixture);
    expect(element.querySelector('app-telemetry-card')).toBeNull();

    // le nouveau trajet est annoncé avant que l'ambulance ne roule
    await push(fixture, { ...newLeg, occurredAt: new Date().toISOString() });
    http.expectOne(ROUTE_URL).flush(route);
    await settle(fixture);

    expect(text(fixture)).toContain('Vers le patient');
    expect(element.querySelector('app-telemetry-card')).not.toBeNull();

    [...element.querySelectorAll('button')].find((b) => b.textContent!.includes('Fermer'))!.click();
    await settle(fixture);
    await push(fixture, { ...newLeg, speed: 15, occurredAt: new Date(Date.now() + 1000).toISOString() });

    expect(element.querySelector('app-telemetry-card')).toBeNull();
  });

  it('simulator sends the chosen leg, from the patient to the hospital', async () => {
    const fixture = TestBed.createComponent(OperatorSupervision);
    const element = fixture.nativeElement as HTMLElement;
    await settle(fixture);
    http.expectOne((r) => r.url === '/api/v1/tracking/ambulances/nearest').flush([]);
    await settle(fixture);

    const button = (label: string) => [...element.querySelectorAll<HTMLButtonElement>('button')]
      .find((b) => b.textContent!.includes(label))!;
    button('Vers l\'hôpital').click();
    await settle(fixture);
    button('Démarrer').click();

    const request = http.expectOne('/api/v1/tracking/simulator/start').request;
    expect(request.body).toMatchObject({
      ambulanceId: '1',
      incidentId: null,
      targetType: 'HOSPITAL',
      origin: { latitude: 36.799999, longitude: 10.185 },
      destination: { latitude: 36.801444, longitude: 10.164316 },
    });
    expect(request.body.speedMps).toBeCloseTo(13.89, 1);
    fixture.destroy();
  });

  async function openOperator(): Promise<ComponentFixture<OperatorSupervision>> {
    const fixture = TestBed.createComponent(OperatorSupervision);
    await settle(fixture);
    http.expectOne((r) => r.url === '/api/v1/tracking/ambulances/nearest').flush([]);
    await settle(fixture);
    return fixture;
  }

  const buttonIn = (element: HTMLElement, label: string) =>
    [...element.querySelectorAll<HTMLButtonElement>('button')].find((b) => b.textContent!.includes(label))!;

  const clickMap = (element: HTMLElement) =>
    element.querySelector('.leaflet-container')!.dispatchEvent(
      new MouseEvent('click', { bubbles: true, clientX: 200, clientY: 150 }));

  it('shows the search center and circle as soon as the map is clicked, and follows the slider', async () => {
    const fixture = await openOperator();
    const element = fixture.nativeElement as HTMLElement;
    expect(element.querySelector('path.lt-radius')).toBeNull();

    buttonIn(element, 'Choisir').click();
    await settle(fixture);
    expect(element.querySelector('app-tracking-map')!.classList).toContain('picking');
    clickMap(element);
    await settle(fixture);
    expect(element.querySelector('.lt-point')!.textContent).toBe('◎');
    expect(element.querySelector('path.lt-radius')).not.toBeNull();

    const slider = element.querySelector<HTMLInputElement>('input[type=range]')!;
    slider.value = '12000';
    slider.dispatchEvent(new Event('input'));
    await settle(fixture);
    expect(text(fixture)).toContain('Rayon : 12 km');

    buttonIn(element, 'Effacer').click();
    await settle(fixture);
    expect(element.querySelector('path.lt-radius')).toBeNull();
    expect(element.querySelector('.lt-point')).toBeNull();
    fixture.destroy();
  });

  it('manual GPS stops the simulation, sends its own point and moves the ambulance at once', async () => {
    const fixture = await openOperator();
    const element = fixture.nativeElement as HTMLElement;

    buttonIn(element, 'Envoyer la position GPS').click();
    http.expectOne('/api/v1/tracking/simulator/stop/1').flush({ ambulanceId: '1', stopped: true });
    const request = http.expectOne(LOCATION_URL);
    expect(request.request.method).toBe('PUT');
    expect(request.request.body).toMatchObject({ latitude: 36.8245, longitude: 10.172 });
    request.flush({ ...location, latitude: 36.8245, longitude: 10.172, targetType: null,
      destinationLatitude: null, destinationLongitude: null, estimatedEtaSeconds: null });
    await settle(fixture);

    expect(element.querySelectorAll('.lt-amb').length).toBe(1);
    fixture.destroy();
  });

  const START_URL = '/api/v1/tracking/simulator/start';
  const STOP_URL = '/api/v1/tracking/simulator/stop/1';
  const G = { latitude: 36.8245, longitude: 10.172 };

  /** Démarre une simulation puis envoie G ; renvoie la requête PUT en attente */
  async function pingDuringSimulation(fixture: ComponentFixture<unknown>) {
    const element = fixture.nativeElement as HTMLElement;
    buttonIn(element, 'Démarrer').click();
    http.expectOne(START_URL).flush(route);
    await settle(fixture);
    buttonIn(element, 'Envoyer la position GPS').click();
    http.expectOne(STOP_URL).flush({ ambulanceId: '1', stopped: true });
    return http.expectOne((r) => r.method === 'PUT' && r.url === LOCATION_URL);
  }

  it('manual GPS during a simulation restarts it from G towards the same destination', async () => {
    const fixture = await openOperator();
    const put = await pingDuringSimulation(fixture);
    expect(put.request.body.speed).toBeCloseTo(13.89, 1);
    put.flush({ ...location, ...G });

    const restart = http.expectOne(START_URL).request.body;
    expect(restart).toMatchObject({
      ambulanceId: '1', targetType: 'PATIENT', origin: G, stepIntervalMs: 1000,
      destination: { latitude: 36.799999, longitude: 10.185 },
    });
    expect(restart.speedMps).toBeCloseTo(13.89, 1);
    fixture.destroy();
  });

  it('manual GPS that triggers the arrival does not restart the simulation', async () => {
    const fixture = await openOperator();
    (await pingDuringSimulation(fixture)).flush({ ...location, ...G, arrivalNotified: true, estimatedEtaSeconds: 0 });

    http.expectNone(START_URL);
    fixture.destroy();
  });

  it('manual GPS without a simulation sends a stationary point and starts the next run from it', async () => {
    const fixture = await openOperator();
    const element = fixture.nativeElement as HTMLElement;

    buttonIn(element, 'Envoyer la position GPS').click();
    http.expectOne(STOP_URL).flush({ ambulanceId: '1', stopped: false });
    const put = http.expectOne(LOCATION_URL);
    expect(put.request.body.speed).toBe(0);
    put.flush({ ...location, ...G, speed: 0 });
    await settle(fixture);
    http.expectNone(START_URL);

    buttonIn(element, 'Démarrer').click();
    expect(http.expectOne(START_URL).request.body.origin).toEqual(G);
    fixture.destroy();
  });

  it('tracker page follows the ambulance from its input and waits on 404', async () => {
    const fixture = TestBed.createComponent(LiveTracker);
    fixture.componentRef.setInput('ambulance', '1');
    await settle(fixture);

    http.expectOne(LOCATION_URL).flush(null, { status: 404, statusText: 'Not Found' });
    await settle(fixture);
    expect(FakeSocket.last.url).toContain('/ws/v1/tracking/live/1');
    expect(text(fixture)).toContain('En attente de la première position');

    FakeSocket.last.onmessage!({ data: JSON.stringify({
      ...location, messageType: 'LOCATION_UPDATE', entityType: 'AMBULANCE', entityId: '1', incidentId: '3',
      dispatchId: null, arrived: false, occurredAt: '2026-12-26T10:00:00Z',
    }) });
    await settle(fixture);
    http.expectOne(ROUTE_URL).flush(route);
    await settle(fixture);

    expect(text(fixture)).toContain('4 min');
    expect(text(fixture)).toContain('Vers le patient');
  });

  it('tracker page writes the looked-up id to the query parameters', async () => {
    const navigate = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
    const fixture = TestBed.createComponent(LiveTracker);
    await settle(fixture);
    const element = fixture.nativeElement as HTMLElement;

    const input = element.querySelector('input')!;
    input.value = ' 12 ';
    input.dispatchEvent(new Event('input'));
    element.querySelector<HTMLButtonElement>('button[type=submit]')!.click();

    expect(navigate).toHaveBeenCalledWith([], expect.objectContaining({ queryParams: { ambulance: '12' } }));
    http.verify();
  });
});
