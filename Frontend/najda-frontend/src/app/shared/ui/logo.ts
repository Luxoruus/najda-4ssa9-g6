import { Component, input } from '@angular/core';

import { NAJDA_BRAND } from './najda-assets';

/**
 * Logo Najda : le cœur ECG de la planche graphique Najda (assets/najda/brand).
 * - variant="light" : sur fond clair (texte foncé) ; variant="dark" : sur fond foncé (texte blanc)
 * - iconOnly : uniquement le symbole (favicon, petits espaces)
 */
@Component({
  selector: 'app-logo',
  template: `
    <span class="logo" [class.dark]="variant() === 'dark'" [style.--size.px]="size()">
      <img class="mark" [src]="icon" alt="" aria-hidden="true" width="256" height="236">
      @if (!iconOnly()) {
        <span class="word">najda</span>
      }
    </span>
  `,
  styles: `
    .logo { display: inline-flex; align-items: center; gap: calc(var(--size) * 0.28); }
    .mark { width: calc(var(--size) * 1.1); height: auto; flex: none; }
    .word {
      font-size: calc(var(--size) * 0.72); font-weight: 700; letter-spacing: -0.5px;
      color: var(--najda-text); line-height: 1;
    }
    .dark .word { color: #fff; }
  `,
})
export class Logo {
  protected readonly icon = NAJDA_BRAND.icon;
  readonly variant = input<'light' | 'dark'>('light');
  readonly iconOnly = input(false);
  readonly size = input(32);
}
