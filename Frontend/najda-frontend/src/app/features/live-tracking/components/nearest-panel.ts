import { Component, DestroyRef, inject, input, output, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { MatSliderModule } from '@angular/material/slider';

import { NotificationService } from '../../../core/services/notification.service';
import { formatDistance } from '../data/geo';
import { TrackingApi } from '../data/tracking.api';
import { LatLng, NearestAmbulance } from '../data/tracking.models';

/** Recherche des ambulances les plus proches d'un point, dans un rayon */
@Component({
  selector: 'app-nearest-panel',
  imports: [MatButtonModule, MatIconModule, MatSliderModule],
  template: `
    <section class="n-card">
      <div class="n-card-head">
        <div>
          <h2 class="n-card-title">Ambulances proches</h2>
          <p class="n-card-sub">Centre : {{ center().latitude.toFixed(4) }}, {{ center().longitude.toFixed(4) }}</p>
        </div>
        <button mat-stroked-button type="button" [class.active]="picking()" (click)="pickCenter.emit()">
          <mat-icon>my_location</mat-icon> {{ picking() ? 'Cliquez la carte' : 'Choisir' }}
        </button>
      </div>

      <label class="radius">
        <span>Rayon : {{ format(radius()) }}</span>
        <mat-slider min="500" max="20000" step="500">
          <!-- (input) et non (valueChange) : ce dernier n'est émis qu'au relâchement -->
          <input matSliderThumb #thumb [value]="radius()" (input)="radiusChange.emit(+thumb.value)"
                 aria-label="Rayon de recherche en mètres">
        </mat-slider>
      </label>

      <div class="btn-row">
        <button mat-flat-button type="button" [disabled]="loading()" (click)="search()">
          <mat-icon>search</mat-icon> Rechercher
        </button>
        @if (results() !== null || areaShown()) {
          <button mat-button type="button" (click)="clear()">Effacer</button>
        }
      </div>

      @if (results(); as list) {
        <ul>
          @for (a of list; track a.ambulanceId) {
            <li>
              <button type="button" (click)="choose.emit(a.ambulanceId)">
                <strong>#{{ a.ambulanceId }}</strong>
                <span>{{ a.trackingActive ? 'En mission' : 'Libre' }}</span>
                <span class="distance">{{ format(a.distanceInMeters) }}</span>
              </button>
            </li>
          } @empty {
            <li class="muted">Aucune ambulance dans ce rayon.</li>
          }
        </ul>
      }
    </section>
  `,
  styles: `
    :host { display: block; }
    .radius { display: flex; flex-direction: column; margin-bottom: 8px; font-size: 12px; font-weight: 500; }
    button.active { background: var(--najda-coral-soft); }
    mat-slider { width: calc(100% - 16px); margin: 0 8px; }
    ul { list-style: none; margin: 12px 0 0; padding: 0; }
    li + li { border-top: 1px solid var(--najda-divider); }
    li button {
      display: flex; align-items: center; gap: 10px; width: 100%; padding: 9px 4px;
      border: none; background: transparent; font: inherit; color: inherit; cursor: pointer; text-align: left;
    }
    li button:hover { background: var(--najda-coral-soft); }
    li button span { color: var(--najda-muted); font-size: 12px; }
    li button .distance { margin-left: auto; font-weight: 600; color: var(--najda-text); }
  `,
})
export class NearestPanel {
  private readonly api = inject(TrackingApi);
  private readonly notify = inject(NotificationService);
  private readonly destroyRef = inject(DestroyRef);

  readonly center = input.required<LatLng>();
  readonly picking = input(false);

  readonly pickCenter = output<void>();
  /** en mètres */
  readonly radius = input.required<number>();
  readonly areaShown = input(false);
  readonly radiusChange = output<number>();
  readonly searched = output<void>();
  readonly cleared = output<void>();
  readonly choose = output<string>();

  protected readonly loading = signal(false);
  protected readonly results = signal<NearestAmbulance[] | null>(null);
  protected readonly format = formatDistance;

  protected search(): void {
    this.loading.set(true);
    this.searched.emit();
    this.api.nearest(this.center(), this.radius(), 10).pipe(takeUntilDestroyed(this.destroyRef)).subscribe({
      next: (list) => {
        this.results.set(list);
        this.loading.set(false);
      },
      error: (err) => {
        this.loading.set(false);
        this.notify.error(err, 'Recherche impossible');
      },
    });
  }

  protected clear(): void {
    this.results.set(null);
    this.cleared.emit();
  }
}
