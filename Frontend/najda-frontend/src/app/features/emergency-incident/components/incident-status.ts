import { Component, computed, input } from '@angular/core';

import { IncidentStatus, STATUS_LABELS } from '../data/incident.models';

/** Pastille colorée du statut d'un incident */
@Component({
  selector: 'app-incident-status',
  template: `<span class="status" [class]="status()">{{ label() }}</span>`,
  styles: `
    .status {
      display: inline-block;
      padding: 2px 10px;
      border-radius: 12px;
      font-size: 12px;
      font-weight: 500;
      white-space: nowrap;
    }
    .OPEN { background: #e3ecfb; color: #0d47a1; }
    .WAITING_AMBULANCE { background: #ffe6d1; color: #8a3c00; }
    .DISPATCHED { background: #fde0e0; color: #8e1b1b; }
    .ON_SITE { background: #efe3f7; color: #5b2a86; }
    .TRANSPORTING { background: #e0e7ff; color: #303f9f; }
    .AT_HOSPITAL { background: #dff3f1; color: #00695c; }
    .CLOSED { background: #e3f1e3; color: #1b5e20; }
    .CANCELLED { background: #ececec; color: #555; }
  `,
})
export class IncidentStatusChip {
  readonly status = input.required<IncidentStatus>();
  protected readonly label = computed(() => STATUS_LABELS[this.status()]);
}
