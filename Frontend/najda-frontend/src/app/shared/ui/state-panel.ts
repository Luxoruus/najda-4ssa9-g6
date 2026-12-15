import { Component, input, output } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';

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
      <span class="halo"><mat-icon>{{ icon() }}</mat-icon></span>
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
    .halo {
      display: inline-flex; align-items: center; justify-content: center; width: 72px; height: 72px;
      border-radius: 50%; background: var(--najda-coral-soft); color: var(--najda-coral); margin-bottom: 10px;
    }
    .compact .halo { width: 52px; height: 52px; margin-bottom: 4px; }
    .halo mat-icon { font-size: 34px; width: 34px; height: 34px; }
    .compact .halo mat-icon { font-size: 26px; width: 26px; height: 26px; }
    .error .halo { background: var(--sev-critical-bg); color: var(--sev-critical); }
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
  readonly retry = output<void>();
}
