import { Component, computed, inject, input } from '@angular/core';
import { takeUntilDestroyed, toObservable } from '@angular/core/rxjs-interop';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { ActivatedRoute, Router } from '@angular/router';
import { distinctUntilChanged } from 'rxjs';
import { MatButtonModule } from '@angular/material/button';
import { MatButtonToggleModule } from '@angular/material/button-toggle';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';

import { PageHeader } from '../../../shared/ui/page-header';
import { StatePanel } from '../../../shared/ui/state-panel';
import { ConnectionBadge } from '../components/connection-badge';
import { TelemetryCard } from '../components/telemetry-card';
import { injectRoutePath } from '../data/route-path';
import { selectAmbulance, Subscription } from '../data/tracking.state';
import { TrackingStore } from '../data/tracking.store';
import { MapDestination, TrackingMap } from '../map/tracking-map';

/**
 * Suivi d'une ambulance ou d'un incident (famille, ou vue dédiée de l'opérateur).
 * L'identifiant est dans l'adresse (?ambulance= ou ?incident=) : actualiser ou partager le lien
 * rouvre le même suivi.
 */
@Component({
  selector: 'app-live-tracker',
  imports: [
    ReactiveFormsModule, MatButtonModule, MatButtonToggleModule, MatFormFieldModule, MatIconModule,
    MatInputModule, PageHeader, StatePanel, ConnectionBadge, TelemetryCard, TrackingMap,
  ],
  providers: [TrackingStore],
  templateUrl: './live-tracker.html',
  styleUrl: './live-tracker.scss',
})
export class LiveTracker {
  protected readonly store = inject(TrackingStore);
  private readonly router = inject(Router);
  private readonly activatedRoute = inject(ActivatedRoute);

  // paramètres d'adresse (withComponentInputBinding)
  readonly ambulance = input<string>();
  readonly incident = input<string>();

  protected readonly form = inject(FormBuilder).nonNullable.group({
    kind: ['ambulance' as 'ambulance' | 'incident'],
    id: ['', [Validators.required, Validators.pattern(/^\s*[\w-]+\s*$/)]],
  });

  protected readonly subscription = computed<Subscription | null>(() => {
    const ambulance = this.ambulance();
    const incident = this.incident();
    if (ambulance) {
      return { kind: 'ambulance', id: ambulance };
    }
    return incident ? { kind: 'incident', id: incident } : null;
  });

  protected readonly tracked = computed(() => {
    const subscription = this.subscription();
    return subscription ? selectAmbulance(this.store.fleet(), subscription) : null;
  });
  protected readonly ambulances = computed(() => {
    const tracked = this.tracked();
    return tracked ? [tracked] : [];
  });
  protected readonly routePath = injectRoutePath(this.tracked);
  protected readonly mapDestination = computed<MapDestination | null>(() => {
    const a = this.tracked();
    return a?.destination ? { position: a.destination, targetType: a.targetType } : null;
  });

  constructor() {
    toObservable(this.subscription).pipe(
      distinctUntilChanged((a, b) => JSON.stringify(a) === JSON.stringify(b)),
      takeUntilDestroyed(),
    ).subscribe((subscription) => {
      if (subscription && subscription.kind !== 'all') {
        this.form.setValue({ kind: subscription.kind, id: subscription.id });
      }
      this.store.connect(subscription);
    });
  }

  protected follow(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    const { kind, id } = this.form.getRawValue();
    this.router.navigate([], {
      relativeTo: this.activatedRoute,
      queryParams: kind === 'ambulance' ? { ambulance: id.trim() } : { incident: id.trim() },
    });
  }
}
