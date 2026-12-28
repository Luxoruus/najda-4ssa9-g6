/** Page Ambulancier : annonce du trajet simulé, rafraîchissement et saisie GPS */
import { TestBed } from '@angular/core/testing';
import { of } from 'rxjs';

import { NotificationService } from '../../../core/services/notification.service';
import { DispatchApi } from '../data/dispatch.api';
import { Dispatch, DispatchStatus } from '../data/dispatch.models';
import { ParamedicMission } from './paramedic-mission';

const ambulance = {
  id: 3, plateNumber: 'SAMU-03', type: 'BASIC', status: 'BUSY', latitude: 36.8065, longitude: 10.158,
};
const hospital = { id: 2, name: 'CHU La Rabta', latitude: 36.8033, longitude: 10.153 };

function dispatch(status: DispatchStatus, changes: Partial<Dispatch> = {}): Dispatch {
  return {
    id: 7, patientId: 9, incidentId: 4, status, severity: 'HIGH', pickupLat: 36.81, pickupLng: 10.16,
    patient: { fullName: 'Patient Test' }, ambulance, hospital, assignedAt: '2026-12-28T10:00:00Z',
    distanceToPatientKm: 1, etaToPatientMinutes: 2, distanceToHospitalKm: 1, etaToHospitalMinutes: 2,
    ...changes,
  } as unknown as Dispatch;
}

describe('paramedic mission page', () => {
  let current: Dispatch;
  const api = {
    getAmbulances: vi.fn(() => of([ambulance])),
    getCurrentForParamedic: vi.fn(() => of(current)),
    updateDispatchStatus: vi.fn((_id: number, status: DispatchStatus) => {
      current = { ...current, status };
      return of(current);
    }),
    updateLiveTrackingLocation: vi.fn(() => of({})),
  };
  const notify = { success: vi.fn(), error: vi.fn() };

  beforeEach(() => {
    vi.useFakeTimers();
    vi.clearAllMocks();
    current = dispatch('ASSIGNED');
    TestBed.configureTestingModule({
      providers: [
        { provide: DispatchApi, useValue: api },
        { provide: NotificationService, useValue: notify },
      ],
    });
  });

  afterEach(() => vi.useRealTimers());

  async function open() {
    const fixture = TestBed.createComponent(ParamedicMission);
    const element = fixture.nativeElement as HTMLElement;
    const wait = async (ms = 0) => {
      await vi.advanceTimersByTimeAsync(ms);
      fixture.detectChanges();
    };
    const click = async (label: string) => {
      [...element.querySelectorAll('button')].find((b) => b.textContent!.includes(label))!.click();
      await wait();
    };
    const banner = () => element.querySelector('.sim-banner')?.textContent!.replace(/\s+/g, ' ').trim() ?? null;
    fixture.detectChanges();
    await wait(10);
    return { fixture, element, wait, click, banner };
  }

  it('announces the simulated trip with a countdown that ends', async () => {
    const page = await open();

    await page.click('Partir en route');

    const message = "Trajet simulé dans 5 s — basculez sur l'onglet Suivi (ambulance #3)";
    expect(notify.success).toHaveBeenCalledWith(message);
    expect(page.banner()).toContain(message);

    await page.wait(2000);
    expect(page.banner()).toContain('dans 3 s');
    await page.wait(4000);
    expect(page.banner()).toBeNull();
  });

  it('announces the hospital leg too', async () => {
    current = dispatch('ON_SITE');
    const page = await open();

    await page.click('Démarrer transport hôpital');

    expect(page.banner()).toContain('Trajet simulé dans 5 s');
  });

  it('warns instead when the hospital has no coordinates', async () => {
    current = dispatch('ON_SITE', { hospital: { ...hospital, latitude: null, longitude: null } });
    const page = await open();

    await page.click('Démarrer transport hôpital');

    expect(page.banner()).toContain("Coordonnées de l'hôpital manquantes");
    expect(page.banner()).not.toContain('Trajet simulé dans');
    expect(page.element.textContent).toContain("Arrivé à l'hôpital");
  });

  it('shows the arrival within 3 s and stops polling once destroyed', async () => {
    current = dispatch('EN_ROUTE');
    const page = await open();
    expect(page.element.textContent).toContain('Arrivé sur place');

    current = dispatch('ON_SITE');
    await page.wait(3000);
    expect(page.element.textContent).toContain('Démarrer transport hôpital');

    page.fixture.destroy();
    const calls = api.getCurrentForParamedic.mock.calls.length;
    await vi.advanceTimersByTimeAsync(10_000);
    expect(api.getCurrentForParamedic).toHaveBeenCalledTimes(calls);
  });

  it('does not overwrite a GPS position being typed', async () => {
    const page = await open();
    const latitude = () => page.element.querySelector<HTMLInputElement>('input[formcontrolname="latitude"]')!;

    current = dispatch('ASSIGNED', { ambulance: { ...current.ambulance!, latitude: 36.82 } });
    await page.wait(3000);
    expect(latitude().value).toBe('36.82');

    latitude().value = '36.9';
    latitude().dispatchEvent(new Event('input'));
    await page.wait(3000);
    expect(latitude().value).toBe('36.9');

    await page.click('Envoyer GPS');
    await page.wait(3000);
    expect(latitude().value).toBe('36.82');
  });
});
