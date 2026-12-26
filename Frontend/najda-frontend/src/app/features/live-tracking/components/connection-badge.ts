import { Component, computed, input } from '@angular/core';

import { Badge, BadgeTone } from '../../../shared/ui/badge';
import { ConnectionStatus } from '../data/tracking.models';

const VIEWS: Record<ConnectionStatus, { label: string; tone: BadgeTone; icon: string }> = {
  CONNECTING: { label: 'Connexion…', tone: 'neutral', icon: 'sync' },
  CONNECTED: { label: 'Connecté', tone: 'normal', icon: 'wifi' },
  RECONNECTING: { label: 'Reconnexion…', tone: 'pending', icon: 'wifi_off' },
};

/** État du flux temps réel */
@Component({
  selector: 'app-connection-badge',
  imports: [Badge],
  host: { role: 'status' },
  template: `<app-badge [tone]="view().tone" [icon]="view().icon">{{ view().label }}</app-badge>`,
})
export class ConnectionBadge {
  readonly status = input.required<ConnectionStatus>();
  protected readonly view = computed(() => VIEWS[this.status()]);
}
