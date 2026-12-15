import { Component, computed, inject } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { NavigationEnd, Router, RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { catchError, filter, map, of, startWith, switchMap, timer } from 'rxjs';
import { MatIconModule } from '@angular/material/icon';
import { MatTooltipModule } from '@angular/material/tooltip';
import { MatBadgeModule } from '@angular/material/badge';

import { NAVIGATION } from './navigation';
import { Logo } from '../../shared/ui/logo';
import { PatientContextService } from '../services/patient-context.service';
import { HealthMonitoringApi } from '../../features/health-monitoring/data/health-monitoring.api';

/** Structure commune : barre du haut blanche avec les espaces en pastilles, sous-onglets, puis la page */
@Component({
  selector: 'app-shell',
  imports: [RouterOutlet, RouterLink, RouterLinkActive, MatIconModule, MatTooltipModule, MatBadgeModule, Logo],
  templateUrl: './shell.html',
  styleUrl: './shell.scss',
})
export class Shell {
  private readonly router = inject(Router);
  private readonly api = inject(HealthMonitoringApi);
  protected readonly navigation = NAVIGATION;
  protected readonly patientContext = inject(PatientContextService);

  private readonly url = toSignal(
    this.router.events.pipe(
      filter((e): e is NavigationEnd => e instanceof NavigationEnd),
      map((e) => e.urlAfterRedirects),
      startWith(this.router.url),
    ),
    { initialValue: this.router.url },
  );

  /** Espace actif (onglet en corail) et ses pages (sous-onglets) */
  protected readonly activeSpace = computed(() =>
    this.navigation.find((space) => this.url().startsWith(space.basePath)) ?? null);

  /** Nombre d'alertes de la dernière heure, affiché sur la cloche */
  protected readonly recentAlerts = toSignal(
    timer(0, 15000).pipe(
      switchMap(() => this.api.getAnomalies().pipe(catchError(() => of([])))),
      map((list) => list.filter((a) => Date.now() - new Date(a.detectedAt).getTime() < 3_600_000).length),
    ),
    { initialValue: 0 },
  );

  protected changePatient(delta: number): void {
    this.patientContext.select(this.patientContext.patientId() + delta);
  }

  protected onPatientInput(value: string): void {
    this.patientContext.select(Number(value));
  }
}
