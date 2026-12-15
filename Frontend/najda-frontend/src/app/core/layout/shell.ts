import { Component, computed, inject } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { NavigationEnd, Router, RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { catchError, filter, map, of, startWith, switchMap, timer } from 'rxjs';
import { MatIconModule } from '@angular/material/icon';
import { MatTooltipModule } from '@angular/material/tooltip';
import { MatBadgeModule } from '@angular/material/badge';
import { MatMenuModule } from '@angular/material/menu';

import { NAVIGATION } from './navigation';
import { AuthService } from '../auth/auth.service';
import { Logo } from '../../shared/ui/logo';
import { PatientContextService } from '../services/patient-context.service';
import { HealthMonitoringApi } from '../../features/health-monitoring/data/health-monitoring.api';

/** Structure commune : barre du haut blanche avec les espaces en pastilles, sous-onglets, puis la page */
@Component({
  selector: 'app-shell',
  imports: [
    RouterOutlet, RouterLink, RouterLinkActive, MatIconModule, MatTooltipModule, MatBadgeModule, MatMenuModule, Logo,
  ],
  templateUrl: './shell.html',
  styleUrl: './shell.scss',
})
export class Shell {
  private readonly router = inject(Router);
  private readonly api = inject(HealthMonitoringApi);
  protected readonly auth = inject(AuthService);
  protected readonly patientContext = inject(PatientContextService);

  /** Espaces visibles : ceux du rôle de l'utilisateur (l'administrateur voit tout) */
  protected readonly navigation = NAVIGATION.filter((space) => this.auth.hasAnyRole([space.role, 'ADMIN']));

  /** La cloche mène aux alertes de l'espace famille */
  protected readonly showAlertsBell = this.auth.hasAnyRole(['FAMILY', 'ADMIN']);

  protected readonly initials = this.auth.displayName
    .split(' ').map((part) => part.charAt(0)).join('').slice(0, 2).toUpperCase();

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

  /** Nombre d'alertes de la dernière heure, affiché sur la cloche (limité à son patient pour une famille) */
  protected readonly recentAlerts = toSignal(
    timer(0, 15000).pipe(
      filter(() => this.showAlertsBell),
      switchMap(() => this.api.getAnomalies(this.patientContext.locked ? this.patientContext.patientId() : undefined)
        .pipe(catchError(() => of([])))),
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
