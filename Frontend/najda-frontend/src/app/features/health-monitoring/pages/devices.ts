import { Component, computed, inject, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { toSignal } from '@angular/core/rxjs-interop';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { catchError, filter, forkJoin, merge, of, startWith, Subject, switchMap, timer } from 'rxjs';
import { MatTableModule } from '@angular/material/table';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatSelectModule } from '@angular/material/select';
import { MatSlideToggleModule } from '@angular/material/slide-toggle';
import { MatTooltipModule } from '@angular/material/tooltip';
import { MatDialog } from '@angular/material/dialog';

import { HealthMonitoringApi } from '../data/health-monitoring.api';
import {
  Device, DEVICE_OFFLINE_AFTER_MS, DEVICE_TYPE_LABELS, DeviceType, SCENARIO_LABELS, SimulationScenario, SimulationStatus,
} from '../data/health-monitoring.models';
import { PatientContextService } from '../../../core/services/patient-context.service';
import { NotificationService } from '../../../core/services/notification.service';
import { PageHeader } from '../../../shared/ui/page-header';
import { StatePanel } from '../../../shared/ui/state-panel';
import { ConfirmData, ConfirmDialog } from '../../../shared/ui/confirm-dialog';

interface ScenarioOption {
  value: SimulationScenario;
  icon: string;
  description: string;
  /** couleur pastel de la carte (identité de la constante concernée) */
  tone: 'coral' | 'move' | 'spo2' | 'hr';
  /** petit tracé décoratif dessiné dans la carte */
  trace: string;
}

/** Administration : appareils des patients et simulateur de montre pour la démonstration */
@Component({
  selector: 'app-devices',
  imports: [
    DatePipe, ReactiveFormsModule, MatTableModule, MatButtonModule, MatIconModule, MatFormFieldModule,
    MatInputModule, MatSelectModule, MatSlideToggleModule, MatTooltipModule, PageHeader, StatePanel,
  ],
  templateUrl: './devices.html',
  styleUrl: './devices.scss',
})
export class Devices {
  private readonly api = inject(HealthMonitoringApi);
  private readonly notify = inject(NotificationService);
  private readonly dialog = inject(MatDialog);
  private readonly patientContext = inject(PatientContextService);

  protected readonly typeLabels: Record<string, string> = DEVICE_TYPE_LABELS;
  protected readonly typeIcons: Record<string, string> = { SMARTWATCH: 'watch', SENSOR: 'sensors', SIMULATOR: 'developer_board' };
  protected readonly typeTones: Record<string, string> = { SMARTWATCH: 'coral', SENSOR: 'hr', SIMULATOR: 'move' };
  protected readonly typeHints: Record<string, string> = {
    SMARTWATCH: 'Portée au poignet', SENSOR: 'Capteur fixe', SIMULATOR: 'Pour la démonstration',
  };
  protected readonly types = Object.keys(DEVICE_TYPE_LABELS) as DeviceType[];
  protected readonly scenarioLabels: Record<string, string> = SCENARIO_LABELS;
  protected readonly scenarios: ScenarioOption[] = [
    {
      value: 'NORMAL', icon: 'favorite', tone: 'coral', description: 'Pouls, SpO2 et température stables',
      trace: 'M0 20 H22 L27 12 L32 28 L37 6 L42 20 H70 L75 13 L80 27 L85 8 L90 20 H120',
    },
    {
      value: 'FALL', icon: 'personal_injury', tone: 'move', description: 'Forte accélération, comme lors d\'une chute',
      trace: 'M0 20 H40 L46 18 L52 22 L58 2 L63 38 L68 14 L73 24 L78 20 H120',
    },
    {
      value: 'LOW_SPO2', icon: 'spo2', tone: 'spo2', description: 'Saturation en oxygène sous le seuil',
      trace: 'M0 10 C20 10 30 11 45 14 S70 26 85 29 S110 31 120 31',
    },
    {
      value: 'HIGH_HEART_RATE', icon: 'ecg_heart', tone: 'hr', description: 'Fréquence cardiaque au-dessus du seuil',
      trace: 'M0 20 H8 L11 10 L14 30 L17 4 L20 20 H32 L35 10 L38 30 L41 4 L44 20 H56 L59 10 L62 30 L65 4 L68 20 H80 L83 10 L86 30 L89 4 L92 20 H120',
    },
  ];
  protected readonly columns = ['serialNumber', 'patientId', 'type', 'lastSeenAt', 'active', 'actions'];

  protected readonly saving = signal(false);
  protected readonly busy = signal(false);
  private readonly reload$ = new Subject<void>();

  /** Appareils et simulations, rechargés après chaque action et toutes les 5 s (compteur de mesures) */
  private readonly data = toSignal(
    merge(this.reload$, timer(0, 5000)).pipe(
      switchMap(() => forkJoin({
        devices: this.api.getDevices().pipe(catchError(() => of(null))),
        simulations: this.api.getSimulations().pipe(catchError(() => of([] as SimulationStatus[]))),
      })),
      startWith(undefined),
    ),
  );

  protected readonly loading = computed(() => this.data() === undefined);
  protected readonly unreachable = computed(() => this.data()?.devices === null);
  protected readonly devices = computed(() => this.data()?.devices ?? []);
  /** Chiffres affichés sous le titre de la page */
  protected readonly stats = computed(() => ({
    total: this.devices().length,
    active: this.devices().filter((d) => d.active).length,
    running: this.simulations().size,
  }));
  protected readonly simulations = computed(() => {
    const byDevice = new Map<string, SimulationStatus>();
    (this.data()?.simulations ?? []).forEach((s) => byDevice.set(s.deviceId, s));
    return byDevice;
  });

  // --- Simulateur ---
  /** Appareils pouvant être simulés : les appareils actifs, simulateurs en premier */
  protected readonly simulable = computed(() => this.devices()
    .filter((d) => d.active)
    .sort((a, b) => Number(b.type === 'SIMULATOR') - Number(a.type === 'SIMULATOR')));
  private readonly chosenDeviceId = signal<string | null>(null);
  protected readonly simDevice = computed(() => {
    const list = this.simulable();
    return list.find((d) => d.id === this.chosenDeviceId())
      ?? list.find((d) => this.simulations().has(d.id))
      ?? list[0] ?? null;
  });
  protected readonly simulation = computed(() => {
    const device = this.simDevice();
    return device ? this.simulations().get(device.id) ?? null : null;
  });
  /** Anneau du compteur : se remplit à chaque minute de simulation (12 mesures à 5 s), jamais vide une fois lancé */
  protected readonly ringProgress = computed(() => {
    const sent = this.simulation()?.measurementsSent ?? 0;
    return sent === 0 ? 0 : (((sent - 1) % 12) + 1) / 12;
  });
  private readonly chosenScenario = signal<SimulationScenario | null>(null);
  protected readonly scenario = computed(() => this.chosenScenario() ?? this.simulation()?.scenario ?? 'NORMAL');
  protected readonly scenarioChanged = computed(() => !!this.simulation() && this.scenario() !== this.simulation()!.scenario);

  protected readonly form = inject(FormBuilder).nonNullable.group({
    serialNumber: ['', [Validators.required, Validators.maxLength(50)]],
    patientId: [this.patientContext.patientId(), [Validators.required, Validators.min(1)]],
    type: ['SIMULATOR' as DeviceType, Validators.required],
  });

  /** En ligne = une mesure reçue il y a moins de 2 minutes */
  protected isOnline(device: Device): boolean {
    return !!device.lastSeenAt && Date.now() - new Date(device.lastSeenAt).getTime() < DEVICE_OFFLINE_AFTER_MS;
  }

  protected setType(type: DeviceType): void {
    this.form.controls.type.setValue(type);
  }

  /** « il y a 3 min », « il y a 2 h »… pour la dernière mesure */
  protected ago(date: string | null): string {
    if (!date) {
      return 'Jamais';
    }
    const seconds = Math.max(0, Math.round((Date.now() - new Date(date).getTime()) / 1000));
    if (seconds < 60) {
      return 'À l\'instant';
    }
    if (seconds < 3600) {
      return `Il y a ${Math.round(seconds / 60)} min`;
    }
    if (seconds < 86_400) {
      return `Il y a ${Math.round(seconds / 3600)} h`;
    }
    return `Il y a ${Math.round(seconds / 86_400)} j`;
  }

  protected chooseDevice(id: string): void {
    this.chosenDeviceId.set(id);
    this.chosenScenario.set(null);
  }

  protected chooseScenario(scenario: SimulationScenario): void {
    this.chosenScenario.set(scenario);
  }

  protected retry(): void {
    this.reload$.next();
  }

  protected create(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    this.saving.set(true);
    this.api.createDevice(this.form.getRawValue()).subscribe({
      next: (device) => {
        this.notify.success(`Appareil ${device.serialNumber} ajouté`);
        this.form.reset({ serialNumber: '', patientId: this.patientContext.patientId(), type: 'SIMULATOR' });
        this.saving.set(false);
        this.reload$.next();
      },
      error: (err) => {
        this.notify.error(err, 'Impossible d\'ajouter l\'appareil');
        this.saving.set(false);
      },
    });
  }

  protected toggleActive(device: Device, active: boolean): void {
    this.api.setDeviceActive(device.id, active).subscribe({
      next: () => {
        this.notify.success(active ? 'Appareil activé' : 'Appareil désactivé');
        this.reload$.next();
      },
      error: (err) => {
        this.notify.error(err);
        this.reload$.next();
      },
    });
  }

  protected remove(device: Device): void {
    this.dialog.open<ConfirmDialog, ConfirmData, boolean>(ConfirmDialog, {
      width: '420px',
      data: {
        title: `Supprimer l'appareil ${device.serialNumber} ?`,
        message: 'Il ne sera plus associé au patient et ses prochaines mesures seront refusées. Cette action est définitive.',
        confirmLabel: 'Supprimer',
      },
    }).afterClosed().pipe(filter(Boolean), switchMap(() => this.api.deleteDevice(device.id))).subscribe({
      next: () => {
        this.notify.success('Appareil supprimé');
        this.reload$.next();
      },
      error: (err) => this.notify.error(err),
    });
  }

  /** Démarre la simulation, ou la relance avec un autre scénario */
  protected startSimulation(): void {
    const device = this.simDevice();
    if (!device) {
      return;
    }
    const scenario = this.scenario();
    this.busy.set(true);
    this.api.startSimulation(device.id, scenario).subscribe({
      next: () => {
        this.notify.success(`Simulation « ${this.scenarioLabels[scenario]} » démarrée`);
        this.chosenScenario.set(null);
        this.busy.set(false);
        this.reload$.next();
      },
      error: (err) => {
        this.notify.error(err, 'Impossible de démarrer la simulation');
        this.busy.set(false);
      },
    });
  }

  protected stopSimulation(): void {
    const device = this.simDevice();
    if (!device) {
      return;
    }
    this.busy.set(true);
    this.api.stopSimulation(device.id).subscribe({
      next: () => {
        this.notify.success('Simulation arrêtée');
        this.busy.set(false);
        this.reload$.next();
      },
      error: (err) => {
        this.notify.error(err);
        this.busy.set(false);
      },
    });
  }
}
