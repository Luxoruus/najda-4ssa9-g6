import { Component, inject } from '@angular/core';
import { MatIconModule } from '@angular/material/icon';

import { AuthService } from './auth.service';
import { Logo } from '../../shared/ui/logo';

/** Compte Keycloak valide mais sans aucun rôle Najda */
@Component({
  selector: 'app-no-access',
  imports: [MatIconModule, Logo],
  template: `
    <div class="screen">
      <app-logo [size]="40" />
      <span class="icon"><mat-icon>lock</mat-icon></span>
      <h1>Accès refusé</h1>
      <p>Le compte <strong>{{ auth.displayName }}</strong> n'a aucun rôle Najda.<br>
        Demandez à l'administrateur de vous attribuer un rôle dans Keycloak.</p>
      <button class="btn-ghost" (click)="auth.logout()"><mat-icon>logout</mat-icon> Se déconnecter</button>
    </div>
  `,
  styles: `
    .screen {
      min-height: 100vh; display: flex; flex-direction: column; align-items: center; justify-content: center;
      gap: 14px; text-align: center; padding: 24px; box-sizing: border-box;
    }
    .icon {
      display: flex; align-items: center; justify-content: center; width: 72px; height: 72px; margin-top: 24px;
      border-radius: 50%; background: var(--sev-critical-bg); color: var(--sev-critical);
    }
    .icon mat-icon { font-size: 34px; width: 34px; height: 34px; }
    h1 { margin: 0; font-size: 26px; }
    p { margin: 0 0 8px; color: var(--najda-muted); line-height: 1.6; }
  `,
})
export class NoAccess {
  protected readonly auth = inject(AuthService);
}
