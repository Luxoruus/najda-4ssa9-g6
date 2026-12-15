import { Component, input } from '@angular/core';

import { NAJDA_ILLUSTRATIONS } from './najda-assets';

/**
 * Cœur anatomique de la planche graphique Najda (assets/najda/illustrations/heart.png).
 * Battement doux, plus rapide en cas d'alerte critique.
 */
@Component({
  selector: 'app-heart-illustration',
  template: `
    <img class="beat" [class.fast]="fast()" [src]="src" alt="Illustration d'un cœur" width="600" height="700">
  `,
  styles: `
    :host { display: block; }
    img { display: block; width: 100%; height: 100%; object-fit: contain; filter: drop-shadow(0 16px 26px rgba(201, 71, 58, 0.22)); }
    .beat { transform-origin: 50% 55%; animation: beat 1.3s ease-in-out infinite; }
    .beat.fast { animation-duration: 0.65s; }
    @keyframes beat {
      0%, 100% { transform: scale(1); }
      14% { transform: scale(1.04); }
      28% { transform: scale(0.99); }
      42% { transform: scale(1.025); }
    }
    @media (prefers-reduced-motion: reduce) { .beat { animation: none; } }
  `,
})
export class HeartIllustration {
  protected readonly src = NAJDA_ILLUSTRATIONS.heart;
  readonly fast = input(false);
}
