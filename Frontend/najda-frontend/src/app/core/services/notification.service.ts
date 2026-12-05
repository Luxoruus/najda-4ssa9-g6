import { inject, Injectable } from '@angular/core';
import { HttpErrorResponse } from '@angular/common/http';
import { MatSnackBar } from '@angular/material/snack-bar';

/** Messages courts en bas de l'écran (succès et erreurs des appels API) */
@Injectable({ providedIn: 'root' })
export class NotificationService {
  private readonly snackBar = inject(MatSnackBar);

  success(message: string): void {
    this.snackBar.open(message, 'OK', { duration: 3000 });
  }

  error(error: unknown, fallback = 'Une erreur est survenue'): void {
    this.snackBar.open(this.describe(error, fallback), 'Fermer', { duration: 6000 });
  }

  /** Lit le ProblemDetail renvoyé par les microservices Najda */
  private describe(error: unknown, fallback: string): string {
    if (error instanceof HttpErrorResponse) {
      if (error.status === 0) {
        return 'Service injoignable : vérifiez qu\'il est démarré';
      }
      const body = error.error as { detail?: string; errors?: Record<string, string> } | null;
      if (body?.errors) {
        const fields = Object.entries(body.errors).map(([field, msg]) => `${field} : ${msg}`);
        return `${body.detail ?? fallback} (${fields.join(', ')})`;
      }
      if (body?.detail) {
        return body.detail;
      }
    }
    return fallback;
  }
}
