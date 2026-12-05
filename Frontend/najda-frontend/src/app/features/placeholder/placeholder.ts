import { Component, input } from '@angular/core';
import { MatCardModule } from '@angular/material/card';
import { MatIconModule } from '@angular/material/icon';

/** Page provisoire pour les espaces que les autres membres de l'équipe vont développer */
@Component({
  selector: 'app-placeholder',
  imports: [MatCardModule, MatIconModule],
  template: `
    <div class="page">
      <mat-card appearance="outlined" class="placeholder">
        <mat-icon class="icon">construction</mat-icon>
        <h1>{{ title() }}</h1>
        <p>Espace en cours de développement — responsable : <strong>{{ owner() }}</strong></p>
        <p class="hint">Service concerné : {{ service() }}</p>
      </mat-card>
    </div>
  `,
  styles: `
    .placeholder { padding: 48px 24px; text-align: center; }
    .icon { font-size: 48px; width: 48px; height: 48px; color: var(--najda-muted); }
    h1 { font-weight: 500; margin: 12px 0 8px; }
    p { margin: 4px 0; }
    .hint { color: var(--najda-muted); }
  `,
})
export class Placeholder {
  // valeurs fournies par la route (data) grâce à withComponentInputBinding
  readonly title = input('Espace en construction');
  readonly owner = input('à définir');
  readonly service = input('');
}
