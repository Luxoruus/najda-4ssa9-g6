import { Component, input } from '@angular/core';
import { MatIconModule } from '@angular/material/icon';

import { PageHeader } from '../../shared/ui/page-header';

/** Espaces que les autres membres de l'équipe vont développer (même structure et même identité visuelle) */
@Component({
  selector: 'app-placeholder',
  imports: [MatIconModule, PageHeader],
  template: `
    <div class="page">
      <app-page-header [title]="title()" [subtitle]="subtitle()" />
      <section class="construction">
        <div class="art">
          <span class="ring r1"></span><span class="ring r2"></span>
          <span class="icon"><mat-icon>{{ icon() }}</mat-icon></span>
        </div>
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
    .art { position: relative; width: 150px; height: 150px; margin-bottom: 24px; }
    .ring { position: absolute; inset: 0; border-radius: 50%; background: var(--najda-coral-soft); }
    .r2 { inset: 22px; background: #ffe2d9; }
    .icon {
      position: absolute; inset: 44px; border-radius: 50%; background: var(--najda-coral); color: #fff;
      display: flex; align-items: center; justify-content: center; box-shadow: 0 10px 24px rgba(233, 99, 77, 0.3);
    }
    .icon mat-icon { font-size: 30px; width: 30px; height: 30px; }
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
}
