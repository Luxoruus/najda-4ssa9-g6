import { Component, inject } from '@angular/core';
import { MAT_DIALOG_DATA, MatDialogModule } from '@angular/material/dialog';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';

export interface ConfirmData {
  title: string;
  message: string;
  confirmLabel: string;
}

/** Fenêtre de confirmation (suppression…) : renvoie true si l'utilisateur confirme */
@Component({
  selector: 'app-confirm-dialog',
  imports: [MatDialogModule, MatButtonModule, MatIconModule],
  template: `
    <div class="body">
      <span class="icon-chip critical"><mat-icon>delete</mat-icon></span>
      <h2>{{ data.title }}</h2>
      <p>{{ data.message }}</p>
    </div>
    <div class="actions">
      <button mat-stroked-button [mat-dialog-close]="false">Annuler</button>
      <button mat-flat-button class="btn-danger" [mat-dialog-close]="true">{{ data.confirmLabel }}</button>
    </div>
  `,
  styles: `
    .body { padding: 24px 24px 8px; }
    h2 { margin: 14px 0 6px; font-size: 18px; font-weight: 700; }
    p { margin: 0; color: var(--najda-muted); }
    .actions { display: flex; justify-content: flex-end; gap: 10px; padding: 16px 24px 24px; }
  `,
})
export class ConfirmDialog {
  protected readonly data = inject<ConfirmData>(MAT_DIALOG_DATA);
}
