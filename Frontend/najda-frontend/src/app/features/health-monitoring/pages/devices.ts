import { Component, computed, inject, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { toSignal } from '@angular/core/rxjs-interop';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { catchError, forkJoin, merge, of, Subject, switchMap, timer } from 'rxjs';
import { MatCardModule } from '@angular/material/card';
import { MatTableModule } from '@angular/material/table';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatSelectModule } from '@angular/material/select';
import { MatSlideToggleModule } from '@angular/material/slide-toggle';
import { MatTooltipModule } from '@angular/material/tooltip';

import { HealthMonitoringApi } from '../data/health-monitoring.api';
import {
  Device, DEVICE_TYPE_LABELS, DeviceType, SCENARIO_LABELS, SimulationScenario, SimulationStatus,
} from '../data/health-monitoring.models';
import { PatientContextService } from '../../../core/services/patient-context.service';
import { NotificationService } from '../../../core/services/notification.service';

/** Administration : appareils des patients et simulateur de montre pour la démonstration */
@Component({
  selector: 'app-devices',
  imports: [
    DatePipe, ReactiveFormsModule, MatCardModule, MatTableModule, MatButtonModule, MatIconModule,
    MatFormFieldModule, MatInputModule, MatSelectModule, MatSlideToggleModule, MatTooltipModule,
  ],
  templateUrl: './devices.html',
  styleUrl: './devices.scss',
})
export class Devices {
  private readonly api = inject(HealthMonitoringApi);
  private readonly notify = inject(NotificationService);
  private readonly patientContext = inject(PatientContextService);

  protected readonly typeLabels: Record<string, string> = DEVICE_TYPE_LABELS;
  protected readonly types = Object.keys(DEVICE_TYPE_LABELS) as DeviceType[];
  protected readonly scenarioLabels = SCENARIO_LABELS;
  protected readonly scenarios = Object.keys(SCENARIO_LABELS) as SimulationScenario[];
  protected readonly columns = ['serialNumber', 'patient', 'type', 'lastSeenAt', 'active', 'simulation', 'actions'];

  /** Scénario choisi dans la liste déroulante de chaque appareil */
  protected readonly selectedScenario = signal<Record<string, SimulationScenario>>({});
  protected readonly saving = signal(false);

  private readonly reload$ = new Subject<void>();

  /** Appareils et simulations, rechargés après chaque action et toutes les 5 s (compteur de mesures) */
  private readonly data = toSignal(
    merge(this.reload$, timer(0, 5000)).pipe(
      switchMap(() => forkJoin({
        devices: this.api.getDevices().pipe(catchError(() => of(null))),
        simulations: this.api.getSimulations().pipe(catchError(() => of([] as SimulationStatus[]))),
      })),
    ),
  );

  protected readonly devices = computed(() => this.data()?.devices ?? []);
  protected readonly unreachable = computed(() => this.data() !== undefined && this.data()?.devices === null);
  protected readonly simulations = computed(() => {
    const byDevice = new Map<string, SimulationStatus>();
    (this.data()?.simulations ?? []).forEach((s) => byDevice.set(s.deviceId, s));
    return byDevice;
  });

  protected readonly form = inject(FormBuilder).nonNullable.group({
    serialNumber: ['', [Validators.required, Validators.maxLength(50)]],
    patientId: [this.patientContext.patientId(), [Validators.required, Validators.min(1)]],
    type: ['SIMULATOR' as DeviceType, Validators.required],
  });

  protected create(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    this.saving.set(true);
    this.api.createDevice(this.form.getRawValue()).subscribe({
      next: (device) => {
        this.notify.success(`Appareil ${device.serialNumber} enregistré`);
        this.form.reset({ serialNumber: '', patientId: this.patientContext.patientId(), type: 'SIMULATOR' });
        this.saving.set(false);
        this.reload$.next();
      },
      error: (err) => {
        this.notify.error(err, 'Impossible d\'enregistrer l\'appareil');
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
      error: (err) => this.notify.error(err),
    });
  }

  protected remove(device: Device): void {
    if (!confirm(`Supprimer l'appareil ${device.serialNumber} ?`)) {
      return;
    }
    this.api.deleteDevice(device.id).subscribe({
      next: () => {
        this.notify.success('Appareil supprimé');
        this.reload$.next();
      },
      error: (err) => this.notify.error(err),
    });
  }

  protected scenarioFor(device: Device): SimulationScenario {
    return this.selectedScenario()[device.id] ?? this.simulations().get(device.id)?.scenario ?? 'NORMAL';
  }

  protected chooseScenario(device: Device, scenario: SimulationScenario): void {
    this.selectedScenario.update((current) => ({ ...current, [device.id]: scenario }));
  }

  protected startSimulation(device: Device): void {
    const scenario = this.scenarioFor(device);
    this.api.startSimulation(device.id, scenario).subscribe({
      next: () => {
        this.notify.success(`Simulation « ${this.scenarioLabels[scenario]} » démarrée`);
        this.reload$.next();
      },
      error: (err) => this.notify.error(err, 'Impossible de démarrer la simulation'),
    });
  }

  protected stopSimulation(device: Device): void {
    this.api.stopSimulation(device.id).subscribe({
      next: () => {
        this.notify.success('Simulation arrêtée');
        this.reload$.next();
      },
      error: (err) => this.notify.error(err),
    });
  }
}
