import { Component, input } from '@angular/core';

/**
 * Illustration médicale d'un cœur (SVG vectoriel, aucune image externe).
 * Volume obtenu par dégradés ; battement doux, plus rapide en cas d'alerte critique.
 */
@Component({
  selector: 'app-heart-illustration',
  template: `
    <svg viewBox="0 0 300 320" [class.fast]="fast()" role="img" aria-label="Illustration d'un cœur">
      <defs>
        <radialGradient id="hb-body" cx="38%" cy="32%" r="75%">
          <stop offset="0" stop-color="#ffb3a1" />
          <stop offset="0.45" stop-color="#f4775b" />
          <stop offset="1" stop-color="#b8372a" />
        </radialGradient>
        <radialGradient id="hb-atrium" cx="40%" cy="35%" r="70%">
          <stop offset="0" stop-color="#f79b86" />
          <stop offset="1" stop-color="#c9473a" />
        </radialGradient>
        <linearGradient id="hb-artery" x1="0" y1="0" x2="1" y2="0">
          <stop offset="0" stop-color="#d9503b" />
          <stop offset="0.45" stop-color="#ff9a82" />
          <stop offset="1" stop-color="#c8432f" />
        </linearGradient>
        <linearGradient id="hb-vein" x1="0" y1="0" x2="1" y2="0">
          <stop offset="0" stop-color="#6f86cf" />
          <stop offset="0.5" stop-color="#a9b8ee" />
          <stop offset="1" stop-color="#6178c4" />
        </linearGradient>
        <radialGradient id="hb-shine" cx="50%" cy="50%" r="50%">
          <stop offset="0" stop-color="#fff" stop-opacity="0.75" />
          <stop offset="1" stop-color="#fff" stop-opacity="0" />
        </radialGradient>
        <radialGradient id="hb-shadow" cx="50%" cy="50%" r="50%">
          <stop offset="0" stop-color="#b8372a" stop-opacity="0.25" />
          <stop offset="1" stop-color="#b8372a" stop-opacity="0" />
        </radialGradient>
      </defs>

      <ellipse cx="165" cy="305" rx="95" ry="12" fill="url(#hb-shadow)" />

      <g class="beat">
        <!-- veine cave supérieure -->
        <path d="M104 150 L106 46" stroke="url(#hb-vein)" stroke-width="26" stroke-linecap="round" fill="none" />
        <ellipse cx="106" cy="44" rx="13" ry="5" fill="#c3cdf3" />

        <!-- crosse de l'aorte et ses branches -->
        <path d="M168 60 L162 18" stroke="url(#hb-artery)" stroke-width="11" stroke-linecap="round" fill="none" />
        <path d="M188 54 L192 14" stroke="url(#hb-artery)" stroke-width="10" stroke-linecap="round" fill="none" />
        <path d="M207 58 L220 22" stroke="url(#hb-artery)" stroke-width="10" stroke-linecap="round" fill="none" />
        <path d="M150 140 C146 92 160 56 194 53 C226 50 242 76 238 118" stroke="url(#hb-artery)"
              stroke-width="30" stroke-linecap="round" fill="none" />

        <!-- oreillette droite -->
        <ellipse cx="90" cy="158" rx="40" ry="46" fill="url(#hb-atrium)" />
        <!-- oreillette gauche -->
        <ellipse cx="226" cy="136" rx="30" ry="24" fill="url(#hb-atrium)" />

        <!-- ventricules -->
        <path fill="url(#hb-body)"
              d="M98 124 C62 140 56 196 84 240 C108 278 160 306 204 301 C232 297 251 270 253 234
                 C257 190 241 150 210 126 C184 106 132 104 98 124 Z" />

        <!-- artères coronaires -->
        <path d="M170 128 C176 170 172 222 196 292" stroke="#a8322a" stroke-width="3.2" fill="none"
              stroke-linecap="round" opacity="0.65" />
        <path d="M176 176 C196 190 214 196 238 194" stroke="#a8322a" stroke-width="2.4" fill="none"
              stroke-linecap="round" opacity="0.5" />
        <path d="M174 222 C160 236 140 244 118 246" stroke="#a8322a" stroke-width="2.2" fill="none"
              stroke-linecap="round" opacity="0.45" />
        <path d="M118 140 C102 170 100 208 116 244" stroke="#a8322a" stroke-width="2.4" fill="none"
              stroke-linecap="round" opacity="0.4" />

        <!-- tronc pulmonaire -->
        <path d="M134 162 C132 128 150 108 182 104" stroke="url(#hb-vein)" stroke-width="24"
              stroke-linecap="round" fill="none" />
        <path d="M180 104 L212 96" stroke="url(#hb-vein)" stroke-width="15" stroke-linecap="round" fill="none" />

        <!-- reflets -->
        <ellipse cx="132" cy="170" rx="34" ry="22" fill="url(#hb-shine)" transform="rotate(-35 132 170)" />
        <ellipse cx="186" cy="62" rx="16" ry="6" fill="#fff" opacity="0.35" transform="rotate(-8 186 62)" />
      </g>
    </svg>
  `,
  styles: `
    :host { display: block; }
    svg { width: 100%; height: 100%; overflow: visible; filter: drop-shadow(0 16px 26px rgba(201, 71, 58, 0.22)); }
    .beat { transform-origin: 160px 190px; animation: beat 1.3s ease-in-out infinite; }
    .fast .beat { animation-duration: 0.65s; }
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
  readonly fast = input(false);
}
