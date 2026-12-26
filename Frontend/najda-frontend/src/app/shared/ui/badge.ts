import { Component, computed, input } from '@angular/core';
import { MatIconModule } from '@angular/material/icon';

import { PublishStatus, Severity, SEVERITY_LABELS } from '../../features/health-monitoring/data/health-monitoring.models';

export type BadgeTone =
  'critical' | 'high' | 'medium' | 'low' | 'normal' | 'transmitted' | 'pending' | 'neutral' | 'coral';

/** Pastille de statut : fond pastel + texte (la couleur n'est jamais la seule information) */
@Component({
  selector: 'app-badge',
  imports: [MatIconModule],
  template: `
    <span class="badge" [class]="tone()">
      @if (icon()) {
        <mat-icon>{{ icon() }}</mat-icon>
      } @else if (dot()) {
        <span class="dot"></span>
      }
      <ng-content />
    </span>
  `,
  styles: `
    .badge {
      display: inline-flex; align-items: center; gap: 5px; white-space: nowrap;
      padding: 3px 10px; border-radius: 999px; font-size: 12px; font-weight: 500; line-height: 18px;
    }
    mat-icon { font-size: 14px; width: 14px; height: 14px; }
    .dot { width: 6px; height: 6px; border-radius: 50%; background: currentColor; }
    .critical { background: var(--sev-critical-bg); color: var(--sev-critical); }
    .high { background: var(--sev-high-bg); color: var(--sev-high); }
    .medium { background: var(--sev-medium-bg); color: var(--sev-medium); }
    .low { background: var(--sev-low-bg); color: var(--sev-low); }
    .normal { background: var(--st-normal-bg); color: var(--st-normal); }
    .transmitted { background: var(--st-transmitted-bg); color: var(--st-transmitted); }
    .pending { background: var(--st-pending-bg); color: var(--st-pending); }
    .neutral { background: #f3f2f0; color: var(--najda-muted); }
    .coral { background: var(--najda-coral-soft); color: var(--najda-coral-deep); }
  `,
})
export class Badge {
  readonly tone = input<BadgeTone>('neutral');
  readonly icon = input<string | null>(null);
  readonly dot = input(false);
}

/** Gravité d'une alerte (Critique, Élevée, Moyenne, Faible) */
@Component({
  selector: 'app-severity-badge',
  imports: [Badge],
  template: `<app-badge [tone]="tone()" [dot]="true">{{ label() }}</app-badge>`,
})
export class SeverityBadge {
  readonly severity = input.required<Severity>();
  protected readonly label = computed(() => SEVERITY_LABELS[this.severity()]);
  protected readonly tone = computed<BadgeTone>(() => ({
    CRITICAL: 'critical', HIGH: 'high', MEDIUM: 'medium', LOW: 'low',
  } as const)[this.severity()]);
}

/** Transmission de l'événement aux autres services (Transmis / En attente) */
@Component({
  selector: 'app-transmission-badge',
  imports: [Badge],
  template: `
    @if (status() === 'PUBLISHED') {
      <app-badge tone="transmitted" icon="check_circle">Transmis</app-badge>
    } @else {
      <app-badge tone="pending" icon="schedule">En attente</app-badge>
    }
  `,
})
export class TransmissionBadge {
  readonly status = input.required<PublishStatus>();
}
