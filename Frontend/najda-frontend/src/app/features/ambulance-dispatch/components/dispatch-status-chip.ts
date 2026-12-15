import { Component, computed, input } from '@angular/core';

import {
  AMBULANCE_STATUS_LABELS,
  AmbulanceStatus,
  DISPATCH_STATUS_LABELS,
  DispatchStatus,
} from '../data/dispatch.models';

/** Pastille colorée du statut d'une mission dispatch */
@Component({
  selector: 'app-dispatch-status',
  template: `<span class="chip" [class]="status()">{{ label() }}</span>`,
  styles: `
    .chip {
      display: inline-block;
      padding: 2px 10px;
      border-radius: 12px;
      font-size: 12px;
      font-weight: 500;
      white-space: nowrap;
    }
    .ASSIGNED { background: #e3ecfb; color: #0d47a1; }
    .EN_ROUTE { background: #fde0e0; color: #8e1b1b; }
    .ON_SITE { background: #efe3f7; color: #5b2a86; }
    .TRANSPORTING { background: #e0e7ff; color: #303f9f; }
    .AT_HOSPITAL { background: #dff3f1; color: #00695c; }
    .COMPLETED { background: #e3f1e3; color: #1b5e20; }
    .CANCELLED { background: #ececec; color: #555; }
  `,
})
export class DispatchStatusChip {
  readonly status = input.required<DispatchStatus>();
  protected readonly label = computed(() => DISPATCH_STATUS_LABELS[this.status()]);
}

/** Pastille colorée du statut d'une ambulance */
@Component({
  selector: 'app-ambulance-status',
  template: `<span class="chip" [class]="status()">{{ label() }}</span>`,
  styles: `
    .chip {
      display: inline-block;
      padding: 2px 10px;
      border-radius: 12px;
      font-size: 12px;
      font-weight: 500;
      white-space: nowrap;
    }
    .AVAILABLE { background: #e3f1e3; color: #1b5e20; }
    .BUSY { background: #fde0e0; color: #8e1b1b; }
    .OFFLINE { background: #ececec; color: #555; }
  `,
})
export class AmbulanceStatusChip {
  readonly status = input.required<AmbulanceStatus>();
  protected readonly label = computed(() => AMBULANCE_STATUS_LABELS[this.status()]);
}
