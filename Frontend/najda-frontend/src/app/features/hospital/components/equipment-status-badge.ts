import { Component, computed, input } from '@angular/core';

import { Badge, BadgeTone } from '../../../shared/ui/badge';
import { EQUIPMENT_STATUS_LABELS, EquipmentStatus } from '../data/hospital.models';

/** Pastille colorée du statut d'un équipement (Disponible, En service, Hors service) */
@Component({
  selector: 'app-equipment-status',
  imports: [Badge],
  template: `<app-badge [tone]="tone()" [dot]="true">{{ label() }}</app-badge>`,
})
export class EquipmentStatusBadge {
  readonly status = input.required<EquipmentStatus>();
  protected readonly label = computed(() => EQUIPMENT_STATUS_LABELS[this.status()]);
  protected readonly tone = computed<BadgeTone>(() => ({
    AVAILABLE: 'normal', IN_USE: 'transmitted', OUT_OF_SERVICE: 'critical',
  } as const)[this.status()]);
}
