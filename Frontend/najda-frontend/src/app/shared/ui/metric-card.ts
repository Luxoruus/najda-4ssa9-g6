import { Component, computed, input } from '@angular/core';
import { MatIconModule } from '@angular/material/icon';

import { Badge, BadgeTone } from './badge';

export type VitalTone = 'hr' | 'spo2' | 'temp' | 'move';

/**
 * Carte d'une constante vitale : fond pastel propre à la constante, grande valeur, statut, seuils
 * et mini-courbe des dernières mesures.
 */
@Component({
  selector: 'app-metric-card',
  imports: [MatIconModule, Badge],
  template: `
    <article class="metric" [class]="tone()" [class.stale]="stale()"
             [class.abnormal]="!stale() && (statusTone() === 'critical' || statusTone() === 'high')">
      <div class="top">
        <span class="icon"><mat-icon>{{ icon() }}</mat-icon></span>
        @if (stale()) {
          <app-badge tone="pending" icon="history">Valeur ancienne</app-badge>
        } @else {
          <app-badge [tone]="statusTone()" [dot]="true">{{ statusLabel() }}</app-badge>
        }
      </div>
      <div class="title">{{ title() }}</div>
      <div class="value">
        @if (value() !== null && value() !== undefined) {
          {{ value() }}<span class="unit">{{ unit() }}</span>
        } @else {
          <span class="none">—</span>
        }
      </div>
      <div class="hint">{{ hint() }}</div>
      @if (spark(); as s) {
        <svg class="spark" viewBox="0 0 100 32" preserveAspectRatio="none" aria-hidden="true">
          <path class="area" [attr.d]="s.area" />
          <path class="line" [attr.d]="s.line" />
        </svg>
      }
    </article>
  `,
  styles: `
    .metric {
      --tone: var(--najda-coral); --tone-bg: var(--najda-coral-soft);
      position: relative; height: 100%; box-sizing: border-box; padding: 18px 20px 58px;
      border-radius: 22px; border: 1px solid transparent; overflow: hidden;
      background: linear-gradient(160deg, #fff 0%, var(--tone-bg) 70%);
      box-shadow: 0 8px 24px rgba(38, 50, 56, 0.05);
    }
    .hr { --tone: var(--vital-hr); --tone-bg: var(--vital-hr-bg); }
    .spo2 { --tone: var(--vital-spo2); --tone-bg: var(--vital-spo2-bg); }
    .temp { --tone: var(--vital-temp); --tone-bg: var(--vital-temp-bg); }
    .move { --tone: var(--vital-move); --tone-bg: var(--vital-move-bg); }
    .abnormal { border-color: var(--sev-critical); box-shadow: 0 0 0 4px rgba(198, 40, 40, 0.08); }
    .top { display: flex; align-items: center; justify-content: space-between; }
    .icon {
      display: inline-flex; align-items: center; justify-content: center; width: 42px; height: 42px;
      border-radius: 14px; background: var(--tone); color: #fff;
      box-shadow: 0 6px 14px color-mix(in srgb, var(--tone) 35%, transparent);
    }
    .icon mat-icon { font-size: 22px; width: 22px; height: 22px; font-variation-settings: 'FILL' 1; }
    .title { margin-top: 16px; font-size: 13px; font-weight: 500; color: var(--najda-muted); }
    .value { margin-top: 2px; font-size: 34px; font-weight: 700; line-height: 1.1; letter-spacing: -0.8px; }
    .abnormal .value { color: var(--sev-critical); }
    .unit { margin-left: 4px; font-size: 14px; font-weight: 500; color: var(--najda-muted); letter-spacing: 0; }
    .none { color: var(--najda-muted); }
    .hint { margin-top: 4px; font-size: 12px; color: var(--najda-muted); }
    .spark { position: absolute; left: 0; right: 0; bottom: 0; width: 100%; height: 48px; }
    .spark .line { fill: none; stroke: var(--tone); stroke-width: 1.6; vector-effect: non-scaling-stroke; }
    .spark .area { fill: color-mix(in srgb, var(--tone) 14%, transparent); stroke: none; }
    .stale .value { color: var(--najda-muted); }
    .stale .icon { background: #c4cacd; box-shadow: none; }
    .stale .spark { filter: grayscale(1); opacity: 0.5; }
  `,
})
export class MetricCard {
  readonly tone = input.required<VitalTone>();
  readonly icon = input.required<string>();
  readonly title = input.required<string>();
  readonly value = input<string | number | null | undefined>(null);
  readonly unit = input('');
  readonly statusTone = input<BadgeTone>('normal');
  readonly statusLabel = input('Normal');
  readonly hint = input('');
  /** true quand la montre n'envoie plus rien : la valeur affichée n'est plus actuelle */
  readonly stale = input(false);
  /** Dernières valeurs (de la plus ancienne à la plus récente) pour la mini-courbe */
  readonly trend = input<(number | null)[]>([]);

  /** Tracé SVG de la mini-courbe (null s'il n'y a pas assez de points) */
  protected readonly spark = computed(() => {
    const points = this.trend().filter((v): v is number => v !== null);
    if (points.length < 2) {
      return null;
    }
    const min = Math.min(...points);
    const max = Math.max(...points);
    const range = max - min;
    // valeur constante : ligne au milieu plutôt que collée en bas
    const coords = points.map((v, i) => [
      (i / (points.length - 1)) * 100,
      range === 0 ? 18 : 28 - ((v - min) / range) * 22,
    ]);
    const line = coords.map(([x, y], i) => `${i === 0 ? 'M' : 'L'}${x.toFixed(1)} ${y.toFixed(1)}`).join(' ');
    return { line, area: `${line} L100 32 L0 32 Z` };
  });
}
