import { Component, input } from '@angular/core';

/**
 * Logo Najda : un cœur traversé par un tracé ECG, avec une petite croix de secours.
 * - variant="light" : sur fond clair (texte foncé) ; variant="dark" : sur fond foncé (texte blanc)
 * - iconOnly : uniquement le symbole (favicon, petits espaces)
 */
@Component({
  selector: 'app-logo',
  template: `
    <span class="logo" [class.dark]="variant() === 'dark'" [style.--size.px]="size()">
      <svg class="mark" viewBox="0 0 48 48" aria-hidden="true">
        <defs>
          <linearGradient id="najda-heart" x1="0" y1="0" x2="1" y2="1">
            <stop offset="0" stop-color="#ff9a7e" />
            <stop offset="1" stop-color="#e9634d" />
          </linearGradient>
        </defs>
        <path fill="url(#najda-heart)"
              d="M24 42.5c-.6 0-1.2-.2-1.7-.6C14.2 35.3 4 27.6 4 17.6 4 11.2 9 6 15.2 6c3.6 0 6.8 1.8 8.8 4.6C26 7.8 29.2 6 32.8 6 39 6 44 11.2 44 17.6c0 10-10.2 17.7-18.3 24.3-.5.4-1.1.6-1.7.6Z" />
        <path d="M8.5 23h8.2l3-6.2 4.6 12.4 3.4-8.2 2 2h9.8" fill="none" stroke="#fff" stroke-width="3.2"
              stroke-linecap="round" stroke-linejoin="round" />
        <circle cx="38" cy="11" r="7" fill="#fff" />
        <path d="M38 7.4v7.2M34.4 11h7.2" stroke="#e9634d" stroke-width="2.6" stroke-linecap="round" />
      </svg>
      @if (!iconOnly()) {
        <span class="word">najda</span>
      }
    </span>
  `,
  styles: `
    .logo { display: inline-flex; align-items: center; gap: calc(var(--size) * 0.28); }
    .mark { width: var(--size); height: var(--size); flex: none; }
    .word {
      font-size: calc(var(--size) * 0.72); font-weight: 700; letter-spacing: -0.5px;
      color: var(--najda-text); line-height: 1;
    }
    .dark .word { color: #fff; }
  `,
})
export class Logo {
  readonly variant = input<'light' | 'dark'>('light');
  readonly iconOnly = input(false);
  readonly size = input(32);
}
