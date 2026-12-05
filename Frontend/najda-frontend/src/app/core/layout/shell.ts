import { Component, inject } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { MatSidenavModule } from '@angular/material/sidenav';
import { MatToolbarModule } from '@angular/material/toolbar';
import { MatListModule } from '@angular/material/list';
import { MatIconModule } from '@angular/material/icon';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';

import { NAVIGATION } from './navigation';
import { PatientContextService } from '../services/patient-context.service';

/** Structure commune : barre du haut, menu par rôle à gauche, page au centre */
@Component({
  selector: 'app-shell',
  imports: [
    FormsModule, RouterOutlet, RouterLink, RouterLinkActive,
    MatSidenavModule, MatToolbarModule, MatListModule, MatIconModule, MatFormFieldModule, MatInputModule,
  ],
  templateUrl: './shell.html',
  styleUrl: './shell.scss',
})
export class Shell {
  protected readonly navigation = NAVIGATION;
  protected readonly patientContext = inject(PatientContextService);

  protected onPatientChange(value: string | number): void {
    this.patientContext.select(Number(value));
  }
}
