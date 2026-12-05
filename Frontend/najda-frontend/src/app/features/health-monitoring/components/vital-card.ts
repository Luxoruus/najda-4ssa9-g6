import { Component, computed, input } from '@angular/core';
import { MatCardModule } from '@angular/material/card';
import { MatIconModule } from '@angular/material/icon';

/** Carte d'une constante vitale : valeur actuelle, unité et état par rapport aux seuils */
@Component({
  selector: 'app-vital-card',
  imports: [MatCardModule, MatIconModule],
  template: `
    <mat-card appearance="outlined" class="vital" [class.alert]="abnormal()">
      <div class="head">
        <mat-icon>{{ icon() }}</mat-icon>
        <span>{{ label() }}</span>
      </div>
      <div class="value">
        @if (value() !== null && value() !== undefined) {
          {{ value() }}<span class="unit">{{ unit() }}</span>
        } @else {
          <span class="none">—</span>
        }
      </div>
      <div class="status">
        @if (value() === null || value() === undefined) {
          Pas de mesure
        } @else if (abnormal()) {
          Hors seuil ({{ range() }})
        } @else {
          Normal ({{ range() }})
        }
      </div>
    </mat-card>
  `,
  styles: `
    .vital { padding: 16px; border-left: 5px solid var(--najda-ok); }
    .vital.alert { border-left-color: var(--najda-danger); background: #fff5f5; }
    .head { display: flex; align-items: center; gap: 8px; color: var(--najda-muted); font-weight: 500; }
    .value { font-size: 36px; font-weight: 500; margin: 8px 0 4px; }
    .unit { font-size: 16px; margin-left: 4px; color: var(--najda-muted); }
    .none { color: var(--najda-muted); }
    .status { font-size: 13px; color: var(--najda-ok); }
    .alert .status { color: var(--najda-danger); font-weight: 500; }
  `,
})
export class VitalCard {
  readonly label = input.required<string>();
  readonly icon = input.required<string>();
  readonly unit = input('');
  readonly value = input<number | null | undefined>(null);
  readonly min = input<number | null>(null);
  readonly max = input<number | null>(null);

  protected readonly abnormal = computed(() => {
    const v = this.value();
    if (v === null || v === undefined) {
      return false;
    }
    const min = this.min();
    const max = this.max();
    return (min !== null && v < min) || (max !== null && v > max);
  });

  protected readonly range = computed(() => {
    const min = this.min();
    const max = this.max();
    if (min !== null && max !== null) {
      return `${min} – ${max}`;
    }
    return min !== null ? `≥ ${min}` : `≤ ${max}`;
  });
}
