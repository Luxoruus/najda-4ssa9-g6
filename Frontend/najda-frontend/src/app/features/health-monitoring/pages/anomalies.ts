import { AfterViewInit, Component, computed, effect, inject, signal, viewChild } from '@angular/core';
import { DatePipe, DecimalPipe } from '@angular/common';
import { toObservable, toSignal } from '@angular/core/rxjs-interop';
import { FormControl, FormGroup, ReactiveFormsModule } from '@angular/forms';
import { catchError, combineLatest, merge, of, startWith, Subject, switchMap, timer } from 'rxjs';
import { MatTableDataSource, MatTableModule } from '@angular/material/table';
import { MatSort, MatSortModule } from '@angular/material/sort';
import { MatPaginator, MatPaginatorIntl, MatPaginatorModule } from '@angular/material/paginator';
import { MatIconModule } from '@angular/material/icon';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatSelectModule } from '@angular/material/select';
import { MatButtonToggleModule } from '@angular/material/button-toggle';
import { MatDatepickerModule } from '@angular/material/datepicker';
import { MatDialog } from '@angular/material/dialog';

import { HealthMonitoringApi } from '../data/health-monitoring.api';
import {
  Anomaly, ANOMALY_ICONS, ANOMALY_LABELS, AnomalyType, PublishStatus, Severity, SEVERITY_LABELS,
} from '../data/health-monitoring.models';
import { PatientContextService } from '../../../core/services/patient-context.service';
import { PageHeader } from '../../../shared/ui/page-header';
import { SeverityBadge, TransmissionBadge } from '../../../shared/ui/badge';
import { StatePanel } from '../../../shared/ui/state-panel';
import { AlertDetail } from './alert-detail';

/** Libellés français de la pagination */
function frenchPaginator(): MatPaginatorIntl {
  const intl = new MatPaginatorIntl();
  intl.itemsPerPageLabel = 'Lignes par page';
  intl.nextPageLabel = 'Page suivante';
  intl.previousPageLabel = 'Page précédente';
  intl.firstPageLabel = 'Première page';
  intl.lastPageLabel = 'Dernière page';
  intl.getRangeLabel = (page, size, length) =>
    length === 0 ? '0 sur 0' : `${page * size + 1}–${Math.min((page + 1) * size, length)} sur ${length}`;
  return intl;
}

/** Historique des alertes (chutes, signes vitaux anormaux, SOS) avec filtres et détail */
@Component({
  selector: 'app-anomalies',
  imports: [
    DatePipe, DecimalPipe, ReactiveFormsModule, MatTableModule, MatSortModule, MatPaginatorModule, MatIconModule,
    MatButtonModule, MatFormFieldModule, MatInputModule, MatSelectModule, MatButtonToggleModule, MatDatepickerModule,
    PageHeader, SeverityBadge, TransmissionBadge, StatePanel,
  ],
  providers: [{ provide: MatPaginatorIntl, useFactory: frenchPaginator }],
  templateUrl: './anomalies.html',
  styleUrl: './anomalies.scss',
})
export class Anomalies implements AfterViewInit {
  private readonly api = inject(HealthMonitoringApi);
  private readonly dialog = inject(MatDialog);
  private readonly patientContext = inject(PatientContextService);
  protected readonly patientId = this.patientContext.patientId;
  /** famille : uniquement son patient (pas de choix « tous les patients ») */
  protected readonly patientLocked = this.patientContext.locked;

  protected readonly anomalyLabels: Record<string, string> = ANOMALY_LABELS;
  protected readonly anomalyIcons: Record<string, string> = ANOMALY_ICONS;
  protected readonly severityLabels: Record<string, string> = SEVERITY_LABELS;
  protected readonly types = Object.keys(ANOMALY_LABELS) as AnomalyType[];
  protected readonly severities: Severity[] = ['CRITICAL', 'HIGH', 'MEDIUM', 'LOW'];
  protected readonly columns = ['detectedAt', 'patientId', 'type', 'severity', 'details', 'position', 'publishStatus', 'action'];

  // --- Filtres ---
  protected readonly scope = signal<'patient' | 'all'>('patient');
  protected readonly search = signal('');
  protected readonly type = signal<AnomalyType | ''>('');
  protected readonly severity = signal<Severity | ''>('');
  protected readonly transmission = signal<PublishStatus | ''>('');
  protected readonly range = new FormGroup({
    start: new FormControl<Date | null>(null),
    end: new FormControl<Date | null>(null),
  });
  private readonly rangeValue = toSignal(this.range.valueChanges, { initialValue: this.range.value });

  private readonly reload$ = new Subject<void>();

  /** Alertes rechargées toutes les 5 s ; undefined = chargement, null = service injoignable */
  private readonly anomalies = toSignal(
    combineLatest([toObservable(this.patientId), toObservable(this.scope)]).pipe(
      switchMap(([patientId, scope]) => merge(timer(0, 5000), this.reload$).pipe(
        switchMap(() => this.api.getAnomalies(scope === 'all' ? undefined : patientId).pipe(catchError(() => of(null)))),
        startWith(undefined),
      )),
    ),
  );

  protected readonly loading = computed(() => this.anomalies() === undefined);
  protected readonly unreachable = computed(() => this.anomalies() === null);

  protected readonly filtered = computed(() => {
    const text = this.search().trim().toLowerCase();
    const { start, end } = this.rangeValue();
    const endOfDay = end ? new Date(end.getFullYear(), end.getMonth(), end.getDate(), 23, 59, 59) : null;
    return (this.anomalies() ?? []).filter((a) => {
      const at = new Date(a.detectedAt);
      return (!this.type() || a.type === this.type())
        && (!this.severity() || a.severity === this.severity())
        && (!this.transmission() || a.publishStatus === this.transmission())
        && (!start || at >= start)
        && (!endOfDay || at <= endOfDay)
        && (!text || `${a.details} ${ANOMALY_LABELS[a.type]} ${a.patientId}`.toLowerCase().includes(text));
    });
  });

  /** Chiffres clés affichés dans l'en-tête (sur la sélection patient / tous les patients, avant filtres) */
  protected readonly kpis = computed(() => {
    const list = this.anomalies() ?? [];
    const today = new Date().toDateString();
    return {
      total: list.length,
      critical: list.filter((a) => a.severity === 'CRITICAL').length,
      pending: list.filter((a) => a.publishStatus === 'PENDING_PUBLISH').length,
      today: list.filter((a) => new Date(a.detectedAt).toDateString() === today).length,
    };
  });

  protected readonly hasFilters = computed(() =>
    !!(this.search() || this.type() || this.severity() || this.transmission()
      || this.rangeValue().start || this.rangeValue().end));

  protected readonly dataSource = new MatTableDataSource<Anomaly>([]);
  private readonly sort = viewChild(MatSort);
  private readonly paginator = viewChild(MatPaginator);

  constructor() {
    effect(() => {
      this.dataSource.data = this.filtered();
    });
    // le tableau n'existe qu'une fois les données chargées : on rebranche tri et pagination
    effect(() => {
      this.dataSource.sort = this.sort() ?? null;
      this.dataSource.paginator = this.paginator() ?? null;
    });
    this.dataSource.sortingDataAccessor = (a, column) =>
      column === 'detectedAt' ? new Date(a.detectedAt).getTime()
        : column === 'severity' ? this.severities.length - this.severities.indexOf(a.severity)
          : (a as unknown as Record<string, string | number>)[column];
  }

  ngAfterViewInit(): void {
    this.dataSource.sort = this.sort() ?? null;
    this.dataSource.paginator = this.paginator() ?? null;
  }

  protected clearFilters(): void {
    this.search.set('');
    this.type.set('');
    this.severity.set('');
    this.transmission.set('');
    this.range.reset();
  }

  protected retry(): void {
    this.reload$.next();
  }

  protected open(anomaly: Anomaly): void {
    this.dialog.open(AlertDetail, {
      data: anomaly,
      width: '460px',
      maxWidth: '100vw',
      height: '100vh',
      position: { right: '0', top: '0' },
      panelClass: 'side-panel',
      autoFocus: false,
    });
  }
}
