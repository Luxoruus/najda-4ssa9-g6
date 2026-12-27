import { Component, computed, input, output } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';

import { NAJDA_STATES, NajdaStateArt } from './najda-assets';

/**
 * État vide ou erreur, réutilisé dans tous les écrans.
 * kind="empty" : rien à afficher ; kind="error" : service injoignable (bouton Réessayer).
 */
@Component({
  selector: 'app-state-panel',
  // l'entrée « title » ne doit pas devenir une infobulle du navigateur
  host: { '[attr.title]': 'null' },
  imports: [MatButtonModule, MatIconModule],
  template: `
    <div class="state" [class.error]="kind() === 'error'" [class.compact]="compact()">
      <img class="art" [src]="artSrc()" alt="" aria-hidden="true" width="180" height="180">
      <h3>{{ title() }}</h3>
      @if (message()) {
        <p>{{ message() }}</p>
      }
      @if (kind() === 'error') {
        <button mat-stroked-button (click)="retry.emit()"><mat-icon>refresh</mat-icon> Réessayer</button>
      }
      <ng-content />
    </div>
  `,
  styles: `
    .state {
      display: flex; flex-direction: column; align-items: center; text-align: center;
      padding: 48px 24px; gap: 6px;
    }
    .state.compact { padding: 28px 16px; }
    .art { width: 130px; height: 130px; object-fit: contain; margin-bottom: 8px; }
    .compact .art { width: 84px; height: 84px; margin-bottom: 2px; }
    h3 { margin: 0; font-size: 16px; font-weight: 600; }
    p { margin: 0 0 10px; max-width: 420px; color: var(--najda-muted); }
  `,
})
export class StatePanel {
  readonly kind = input<'empty' | 'error'>('empty');
  readonly icon = input('inbox');
  readonly title = input.required<string>();
  readonly message = input('');
  readonly compact = input(false);
  /** Illustration ; déduite de kind / icon si elle n'est pas précisée */
  readonly art = input<NajdaStateArt | null>(null);

  protected readonly artSrc = computed(() => {
    const art = this.art()
      ?? (this.kind() === 'error' ? 'offline'
        : ['watch_off', 'devices_other'].includes(this.icon()) ? 'device'
        : ['verified_user', 'filter_alt_off'].includes(this.icon()) ? 'alerts'
        : 'empty');
    return NAJDA_STATES[art];
  });
  readonly retry = output<void>();
}
