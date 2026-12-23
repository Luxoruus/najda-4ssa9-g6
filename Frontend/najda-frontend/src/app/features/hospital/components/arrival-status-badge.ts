import { Component, computed, input } from '@angular/core';

import { Badge, BadgeTone } from '../../../shared/ui/badge';
import { ARRIVAL_STATUS_LABELS, ArrivalStatus } from '../data/hospital.models';

/** Pastille colorée du statut d'une arrivée (Annoncé, En route, Arrivé, Annulé) */
@Component({
  selector: 'app-arrival-status',
  imports: [Badge],
  template: `<app-badge [tone]="tone()" [dot]="true">{{ label() }}</app-badge>`,
})
export class ArrivalStatusBadge {
  readonly status = input.required<ArrivalStatus>();
  protected readonly label = computed(() => ARRIVAL_STATUS_LABELS[this.status()]);
  protected readonly tone = computed<BadgeTone>(() => ({
    ANNOUNCED: 'pending', EN_ROUTE: 'transmitted', ARRIVED: 'normal', CANCELLED: 'neutral',
  } as const)[this.status()]);
}
