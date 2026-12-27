import { Component, computed, inject, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { toSignal } from '@angular/core/rxjs-interop';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { catchError, forkJoin, map, merge, of, Subject, switchMap, timer } from 'rxjs';
import { MatCardModule } from '@angular/material/card';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatSelectModule } from '@angular/material/select';
import { MatSlideToggleModule } from '@angular/material/slide-toggle';
import { MatTooltipModule } from '@angular/material/tooltip';

import { DispatchApi } from '../data/dispatch.api';
import {
  Ambulance,
  Crew,
  CrewMember,
  CrewMemberRole,
  ROLE_LABELS,
} from '../data/dispatch.models';
import { NotificationService } from '../../../core/services/notification.service';

interface CrewSnapshot {
  crews: Crew[];
  ambulances: Ambulance[];
  unreachable: boolean;
}

/** Administration : gestion des équipages (DRIVER, PARAMEDIC, DOCTOR) et gardes */
@Component({
  selector: 'app-crew-management',
  imports: [
    DatePipe,
    ReactiveFormsModule,
    MatCardModule,
    MatButtonModule,
    MatIconModule,
    MatFormFieldModule,
    MatInputModule,
    MatSelectModule,
    MatSlideToggleModule,
    MatTooltipModule,
  ],
  templateUrl: './crew-management.html',
  styleUrl: './crew-management.scss',
})
export class CrewManagement {
  private readonly api = inject(DispatchApi);
  private readonly notify = inject(NotificationService);
  private readonly fb = inject(FormBuilder);

  protected readonly roleLabels = ROLE_LABELS;
  protected readonly roles: CrewMemberRole[] = ['DRIVER', 'PARAMEDIC', 'DOCTOR'];

  private readonly reload$ = new Subject<void>();
  protected readonly activeOnly = signal(false);
  protected readonly showCreate = signal(false);
  protected readonly addingMemberForCrewId = signal<number | null>(null);
  protected readonly saving = signal(false);

  protected readonly createForm = this.fb.nonNullable.group({
    name: ['', Validators.required],
    ambulanceId: [null as number | null],
    active: [true],
    memberFullName: ['', Validators.required],
    memberRole: ['PARAMEDIC' as CrewMemberRole, Validators.required],
    memberPhone: [''],
    memberKeycloakUserId: [''],
  });

  protected readonly memberForm = this.fb.nonNullable.group({
    fullName: ['', Validators.required],
    role: ['PARAMEDIC' as CrewMemberRole, Validators.required],
    phone: [''],
    keycloakUserId: [''],
  });

  private readonly snapshot = toSignal(
    merge(timer(0, 15_000), this.reload$).pipe(
      switchMap(() =>
        forkJoin({
          crews: this.api.getCrews(),
          ambulances: this.api.getAmbulances(),
        }).pipe(
          map((res): CrewSnapshot => ({ ...res, unreachable: false })),
          catchError(() => of<CrewSnapshot>({ crews: [], ambulances: [], unreachable: true })),
        ),
      ),
    ),
    { initialValue: { crews: [], ambulances: [], unreachable: false } },
  );

  protected readonly unreachable = computed(() => this.snapshot().unreachable);
  protected readonly ambulances = computed(() => this.snapshot().ambulances);
  protected readonly crews = computed(() => {
    const onlyActive = this.activeOnly();
    return this.snapshot().crews.filter((c) => !onlyActive || c.active);
  });

  protected createCrew(): void {
    if (this.createForm.invalid) {
      this.createForm.markAllAsTouched();
      return;
    }
    const raw = this.createForm.getRawValue();
    this.saving.set(true);
    this.api
      .createCrew({
        name: raw.name.trim(),
        ambulanceId: raw.ambulanceId ?? 0,
        active: raw.active,
        members: [
          {
            fullName: raw.memberFullName.trim(),
            role: raw.memberRole,
            phone: raw.memberPhone.trim() || null,
            keycloakUserId: raw.memberKeycloakUserId.trim() || null,
          },
        ],
      })
      .subscribe({
        next: (created) => {
          this.notify.success(`Équipage « ${created.name} » créé`);
          this.saving.set(false);
          this.showCreate.set(false);
          this.createForm.reset({
            name: '',
            ambulanceId: null,
            active: true,
            memberFullName: '',
            memberRole: 'PARAMEDIC',
            memberPhone: '',
            memberKeycloakUserId: '',
          });
          this.reload$.next();
        },
        error: (err) => {
          this.notify.error(err, 'Impossible de créer l\'équipage');
          this.saving.set(false);
        },
      });
  }

  protected toggleActivation(crew: Crew, active: boolean): void {
    this.api.setCrewActivation(crew.id, active).subscribe({
      next: () => {
        this.notify.success(`${crew.name} : garde ${active ? 'activée' : 'terminée'}`);
        this.reload$.next();
      },
      error: (err) => {
        this.notify.error(err, 'Modification de garde impossible');
        this.reload$.next();
      },
    });
  }

  protected openAddMember(crewId: number): void {
    if (this.addingMemberForCrewId() === crewId) {
      this.addingMemberForCrewId.set(null);
      return;
    }
    this.memberForm.reset({ fullName: '', role: 'PARAMEDIC', phone: '', keycloakUserId: '' });
    this.addingMemberForCrewId.set(crewId);
  }

  protected addMember(crewId: number): void {
    if (this.memberForm.invalid) {
      this.memberForm.markAllAsTouched();
      return;
    }
    const raw = this.memberForm.getRawValue();
    this.api
      .addCrewMember(crewId, {
        fullName: raw.fullName.trim(),
        role: raw.role,
        phone: raw.phone.trim() || null,
        keycloakUserId: raw.keycloakUserId.trim() || null,
      })
      .subscribe({
        next: () => {
          this.notify.success('Membre ajouté à l\'équipage');
          this.addingMemberForCrewId.set(null);
          this.reload$.next();
        },
        error: (err) => this.notify.error(err, 'Impossible d\'ajouter le membre'),
      });
  }

  protected removeMember(crew: Crew, member: CrewMember): void {
    this.api.removeCrewMember(crew.id, member.id).subscribe({
      next: () => {
        this.notify.success(`${member.fullName} retiré de ${crew.name}`);
        this.reload$.next();
      },
      error: (err) => this.notify.error(err, 'Impossible de retirer ce membre'),
    });
  }

  protected deleteCrew(crew: Crew): void {
    if (!confirm(`Supprimer l'équipage « ${crew.name} » ?`)) return;
    this.api.deleteCrew(crew.id).subscribe({
      next: () => {
        this.notify.success(`Équipage « ${crew.name} » supprimé`);
        this.reload$.next();
      },
      error: (err) => this.notify.error(err, 'Suppression impossible'),
    });
  }
}
