import { Component, computed, DestroyRef, effect, inject, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { toObservable, toSignal } from '@angular/core/rxjs-interop';
import { RouterLink } from '@angular/router';
import { catchError, EMPTY, merge, of, startWith, Subject, Subscription, switchMap, takeWhile, timer } from 'rxjs';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';

import { HealthMonitoringApi } from '../data/health-monitoring.api';
import { Anomaly } from '../data/health-monitoring.models';
import { PatientContextService } from '../../../core/services/patient-context.service';
import { Logo } from '../../../shared/ui/logo';
import { NAJDA_STATES } from '../../../shared/ui/najda-assets';
import { AuthService } from '../../../core/auth/auth.service';

/**
 * Espace personne âgée : plein écran, un seul grand bouton SOS, texte large et contrasté.
 * La confirmation n'apparaît qu'après la réponse du serveur (alerte enregistrée), puis affiche le vrai statut
 * de transmission au centre d'urgence (sans promettre une prise en charge que le service ne connaît pas).
 */
@Component({
  selector: 'app-sos',
  imports: [DatePipe, RouterLink, MatButtonModule, MatIconModule, Logo],
  template: `
    <div class="screen" [class.success]="!!sent()">
      <header>
        <app-logo [size]="36" />
        <div class="who">
          <span>Patient #{{ patientId() }}</span>
          @if (auth.isAdmin) {
            <a routerLink="/admin/appareils" class="exit">Quitter</a>
          } @else if (auth.enabled) {
            <button class="exit" (click)="auth.logout()">Se déconnecter</button>
          }
        </div>
      </header>

      <main>
        @if (sent(); as alert) {
          <!-- Confirmation : le serveur a enregistré l'alerte ; on affiche ensuite le vrai statut de transmission -->
          <div class="confirm" role="status" aria-live="polite">
            <img class="art" [src]="states.success" alt="" aria-hidden="true" width="180" height="180">
            <h1>ALERTE ENVOYÉE !</h1>
            <p class="lead">Votre demande d'aide est bien enregistrée.</p>
            @if (alert.publishStatus === 'PUBLISHED') {
              <p class="transmission ok"><mat-icon>verified</mat-icon> Transmise à la plateforme d'urgence Najda</p>
            } @else {
              <p class="transmission wait"><span class="spinner"></span> Transmission à la plateforme d'urgence en cours…</p>
            }
            <p>Votre famille et l'opérateur Najda sont prévenus. Restez calme et, si vous le pouvez, restez où vous êtes.</p>
            @if (alert.publishStatus !== 'PUBLISHED') {
              <p class="call">Si c'est très urgent, appelez aussi le <strong>190</strong>.</p>
            }
            <p class="time">Enregistrée à {{ alert.detectedAt | date: 'HH:mm' }}</p>
            <button mat-stroked-button class="back" (click)="reset()">Retour</button>
          </div>
        } @else if (failed()) {
          <!-- Échec : l'alerte n'est PAS partie -->
          <div class="failure" role="alert">
            <img class="art" [src]="states.offline" alt="" aria-hidden="true" width="180" height="180">
            <h1>L'alerte n'a pas pu être envoyée</h1>
            <p>Vérifiez la connexion internet de l'appareil, puis réessayez.</p>
            <p class="call">En cas d'urgence, appelez le <strong>190</strong> (SAMU).</p>
            <button class="retry" (click)="send()" [disabled]="sending()">
              <mat-icon>refresh</mat-icon> {{ sending() ? 'Envoi en cours…' : 'Réessayer' }}
            </button>
            <button mat-button class="back-link" (click)="failed.set(false)">Retour</button>
          </div>
        } @else {
          <h1>Besoin d'aide ?</h1>
          <p class="lead">Appuyez sur le bouton rouge pour prévenir les secours.</p>

          <button class="sos" [disabled]="!device() || sending()" (click)="send()"
                  [attr.aria-label]="'Envoyer une alerte SOS'">
            <mat-icon class="sos-icon">e911_emergency</mat-icon>
            <span class="sos-label">SOS</span>
            <span class="sos-hint">{{ sending() ? 'Envoi en cours…' : 'Appuyer ici' }}</span>
          </button>

          @if (devices() === undefined) {
            <p class="info">Connexion à la montre…</p>
          } @else if (devices() === null) {
            <p class="info warn"><mat-icon>cloud_off</mat-icon> Service indisponible. En cas d'urgence, appelez le 190.</p>
          } @else if (!device()) {
            <p class="info warn"><mat-icon>watch_off</mat-icon> Aucune montre active pour ce patient.</p>
          } @else if (device(); as d) {
            <p class="info"><mat-icon>watch</mat-icon> Montre {{ d.serialNumber }} connectée</p>
          }
        }
      </main>
    </div>
  `,
  styles: `
    .screen {
      min-height: 100vh; display: flex; flex-direction: column; box-sizing: border-box;
      background: radial-gradient(circle at 50% 45%, #fff 0%, #fff6f3 60%, #fdeee9 100%);
    }
    .screen.success { background: radial-gradient(circle at 50% 45%, #fff 0%, #f1faf4 70%); }
    header { display: flex; align-items: center; justify-content: space-between; padding: 24px 40px; }
    .who { display: flex; align-items: center; gap: 16px; font-size: 16px; color: var(--najda-muted); }
    .exit {
      color: var(--najda-muted); font-size: 14px; text-decoration: underline; background: none; border: none;
      cursor: pointer; font-family: inherit; padding: 0;
    }
    main {
      flex: 1; display: flex; flex-direction: column; align-items: center; justify-content: center;
      padding: 0 24px 64px; text-align: center;
    }
    h1 { margin: 0; font-size: 44px; font-weight: 700; letter-spacing: -0.5px; color: #1d2328; }
    .lead { margin: 10px 0 40px; font-size: 22px; color: #4a565c; }
    .sos {
      width: 340px; height: 340px; border-radius: 50%; border: none; cursor: pointer; color: #fff;
      display: flex; flex-direction: column; align-items: center; justify-content: center; gap: 2px;
      background: radial-gradient(circle at 35% 30%, #e53935 0%, #c62828 55%, #a51e1e 100%);
      box-shadow: 0 20px 40px rgba(198, 40, 40, 0.35), 0 0 0 18px rgba(198, 40, 40, 0.1), 0 0 0 36px rgba(198, 40, 40, 0.05);
      transition: transform 0.12s;
      animation: breathe 2.4s ease-in-out infinite;
    }
    .sos:active:not(:disabled) { transform: scale(0.96); }
    .sos:disabled { background: #b8bfc3; box-shadow: none; cursor: not-allowed; animation: none; }
    .sos-icon { font-size: 48px; width: 48px; height: 48px; }
    .sos-label { font-size: 88px; font-weight: 700; letter-spacing: 6px; line-height: 1; }
    .sos-hint { font-size: 20px; font-weight: 500; opacity: 0.95; }
    @keyframes breathe {
      0%, 100% { box-shadow: 0 20px 40px rgba(198, 40, 40, 0.35), 0 0 0 18px rgba(198, 40, 40, 0.1), 0 0 0 36px rgba(198, 40, 40, 0.05); }
      50% { box-shadow: 0 20px 40px rgba(198, 40, 40, 0.35), 0 0 0 24px rgba(198, 40, 40, 0.08), 0 0 0 48px rgba(198, 40, 40, 0.03); }
    }
    @media (prefers-reduced-motion: reduce) { .sos { animation: none; } }
    .info { display: flex; align-items: center; gap: 8px; margin: 48px 0 0; font-size: 18px; color: #4a565c; }
    .info.warn { color: var(--sev-critical); font-weight: 500; }
    .confirm, .failure { display: flex; flex-direction: column; align-items: center; }
    .check, .cross {
      display: flex; align-items: center; justify-content: center; width: 150px; height: 150px; border-radius: 50%;
      color: #fff; margin-bottom: 32px;
    }
    .check { background: var(--st-normal); box-shadow: 0 0 0 18px rgba(72, 163, 107, 0.14); }
    .cross { background: var(--sev-critical); box-shadow: 0 0 0 18px rgba(198, 40, 40, 0.12); }
    .check mat-icon, .cross mat-icon { font-size: 88px; width: 88px; height: 88px; }
    .art { width: 170px; height: 170px; object-fit: contain; margin-bottom: 24px; }
    .confirm h1 { color: #2f7a4c; }
    .confirm p, .failure p { margin: 6px 0; font-size: 22px; color: #36424a; }
    .confirm .lead { margin: 12px 0 4px; font-size: 28px; font-weight: 600; color: #1d2328; }
    .transmission {
      display: inline-flex; align-items: center; gap: 10px; margin: 18px 0 10px !important; padding: 10px 20px;
      border-radius: 999px; font-size: 20px !important; font-weight: 600;
    }
    .transmission mat-icon { font-size: 26px; width: 26px; height: 26px; }
    .transmission.ok { background: var(--st-transmitted-bg); color: var(--st-transmitted) !important; }
    .transmission.wait { background: var(--st-pending-bg); color: var(--st-pending) !important; }
    .spinner {
      width: 20px; height: 20px; border-radius: 50%; border: 3px solid currentColor; border-right-color: transparent;
      animation: spin 0.9s linear infinite;
    }
    @keyframes spin { to { transform: rotate(360deg); } }
    .time { font-size: 16px !important; color: var(--najda-muted) !important; margin-top: 16px !important; }
    .back { margin-top: 32px; height: 52px; padding: 0 32px; font-size: 18px; }
    .failure h1 { font-size: 36px; color: var(--sev-critical); margin-bottom: 8px; }
    .call strong { font-size: 26px; }
    .retry {
      display: inline-flex; align-items: center; gap: 10px; margin-top: 28px; height: 64px; padding: 0 40px;
      border: none; border-radius: 999px; background: var(--sev-critical); color: #fff; font: inherit;
      font-size: 22px; font-weight: 700; cursor: pointer;
    }
    .retry mat-icon { font-size: 28px; width: 28px; height: 28px; }
    .retry:disabled { opacity: 0.7; cursor: wait; }
    .back-link { margin-top: 14px; font-size: 16px; }
    @media (max-height: 780px) {
      header { padding: 14px 32px; }
      main { padding-bottom: 24px; }
      h1 { font-size: 36px; }
      .lead { margin: 6px 0 24px; font-size: 19px; }
      .sos { width: 270px; height: 270px; }
      .sos-label { font-size: 72px; }
      .info { margin-top: 32px; }
      .check, .cross { width: 110px; height: 110px; margin-bottom: 18px; }
      .check mat-icon, .cross mat-icon { font-size: 64px; width: 64px; height: 64px; }
      .art { width: 120px; height: 120px; margin-bottom: 14px; }
      .back { margin-top: 18px; }
    }
    @media (max-width: 640px) {
      header { padding: 16px 20px; }
      h1 { font-size: 34px; }
      .lead { font-size: 18px; margin-bottom: 32px; }
      .sos { width: 270px; height: 270px; }
      .sos-label { font-size: 70px; }
    }
  `,
})
export class Sos {
  protected readonly states = NAJDA_STATES;
  private readonly api = inject(HealthMonitoringApi);
  protected readonly auth = inject(AuthService);
  protected readonly patientId = inject(PatientContextService).patientId;

  protected readonly sending = signal(false);
  protected readonly sent = signal<Anomaly | null>(null);
  protected readonly failed = signal(false);
  private readonly reload$ = new Subject<void>();
  private tracking?: Subscription;

  /** Appareils du patient : undefined = chargement, null = service injoignable */
  protected readonly devices = toSignal(
    merge(toObservable(this.patientId), this.reload$).pipe(
      switchMap(() => this.api.getDevices(this.patientId()).pipe(catchError(() => of(null)), startWith(undefined))),
    ),
  );
  protected readonly device = computed(() => (this.devices() ?? []).find((d) => d.active) ?? null);

  constructor() {
    // un autre patient sélectionné : on revient à l'écran du bouton
    effect(() => {
      this.patientId();
      this.reset();
      this.failed.set(false);
    });
    inject(DestroyRef).onDestroy(() => this.tracking?.unsubscribe());
  }

  protected reset(): void {
    this.tracking?.unsubscribe();
    this.sent.set(null);
  }

  /** Tant que l'alerte est « en attente », on relit son statut toutes les 5 s jusqu'à sa transmission */
  private track(anomaly: Anomaly): void {
    this.tracking?.unsubscribe();
    if (anomaly.publishStatus === 'PUBLISHED') {
      return;
    }
    this.tracking = timer(5000, 5000).pipe(
      switchMap(() => this.api.getAnomaly(anomaly.id).pipe(catchError(() => EMPTY))),
      takeWhile((a) => a.publishStatus !== 'PUBLISHED', true),
    ).subscribe((a) => this.sent.set(a));
  }

  protected send(): void {
    const device = this.device();
    if (!device || this.sending()) {
      if (!device) {
        this.reload$.next();
      }
      return;
    }
    this.sending.set(true);
    this.api.triggerSos(device.id).subscribe({
      next: (anomaly) => {
        this.sent.set(anomaly);
        this.track(anomaly);
        this.failed.set(false);
        this.sending.set(false);
      },
      error: () => {
        this.failed.set(true);
        this.sending.set(false);
      },
    });
  }
}
