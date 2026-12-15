import { Component, input } from '@angular/core';
import { MatIconModule } from '@angular/material/icon';

import { PageHeader } from '../../shared/ui/page-header';
import { NAJDA_ILLUSTRATIONS } from '../../shared/ui/najda-assets';

/** Espaces que les autres membres de l'équipe vont développer (même structure et même identité visuelle) */
@Component({
  selector: 'app-placeholder',
  imports: [MatIconModule, PageHeader],
  template: `
    <div class="page">
      <app-page-header [title]="title()" [subtitle]="subtitle()" />
      <section class="construction">
        <img class="art" [src]="artSrc()" alt="" aria-hidden="true" width="300" height="300">
        <h2>Module en construction</h2>
        <p>Nous préparons cet espace pour vous offrir une meilleure expérience.</p>
        @if (service()) {
          <span class="service">{{ service() }}</span>
        }
      </section>
    </div>
  `,
  styles: `
    .construction {
      position: relative; overflow: hidden; display: flex; flex-direction: column; align-items: center;
      text-align: center; padding: 64px 24px 72px; border-radius: 28px; border: 1px solid #fbe6df;
      background:
        radial-gradient(circle at 50% 30%, #ffe3da 0%, rgba(255, 227, 218, 0) 45%),
        linear-gradient(180deg, #fff6f3 0%, #ffffff 70%);
      box-shadow: 0 10px 40px rgba(233, 99, 77, 0.08);
    }
    .art { width: 220px; height: auto; margin-bottom: 4px; }
    h2 { margin: 16px 0 6px; font-size: 20px; font-weight: 700; }
    p { margin: 0; color: var(--najda-muted); max-width: 420px; }
    .service { margin-top: 18px; font-size: 12px; color: var(--najda-muted); }
  `,
})
export class Placeholder {
  // valeurs fournies par la route (data) grâce à withComponentInputBinding
  readonly title = input('Espace');
  readonly subtitle = input('');
  readonly icon = input('construction');
  readonly service = input('');
  /** Illustration Najda de l'espace (route data « art ») */
  readonly art = input<keyof typeof NAJDA_ILLUSTRATIONS>('shield');

  protected artSrc() {
    return NAJDA_ILLUSTRATIONS[this.art()] ?? NAJDA_ILLUSTRATIONS.shield;
  }
}
