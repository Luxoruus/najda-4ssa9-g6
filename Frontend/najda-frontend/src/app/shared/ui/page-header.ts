import { Component, input } from '@angular/core';

/** En-tête commun : titre + sous-titre à gauche, actions (projetées) à droite */
@Component({
  selector: 'app-page-header',
  // l'entrée « title » ne doit pas devenir une infobulle du navigateur
  host: { '[attr.title]': 'null' },
  template: `
    <header class="head">
      <div class="titles">
        <h1>{{ title() }}</h1>
        @if (subtitle()) {
          <p>{{ subtitle() }}</p>
        }
      </div>
      <div class="actions"><ng-content /></div>
    </header>
  `,
  styles: `
    .head {
      display: flex; align-items: flex-end; justify-content: space-between; gap: 16px;
      flex-wrap: wrap; margin: 4px 0 22px;
    }
    h1 { margin: 0; font-size: 26px; font-weight: 700; letter-spacing: -0.3px; }
    p { margin: 4px 0 0; color: var(--najda-muted); font-size: 14px; }
    .actions { display: flex; align-items: center; gap: 10px; flex-wrap: wrap; }
    .actions:empty { display: none; }
  `,
})
export class PageHeader {
  readonly title = input.required<string>();
  readonly subtitle = input('');
}
