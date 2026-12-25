import { Injectable } from '@angular/core';
import { NativeDateAdapter } from '@angular/material/core';

/**
 * Le NativeDateAdapter de l'application lit une date tapée avec Date.parse, qui ne comprend pas JJ/MM/AAAA
 * (« 14/02/1941 » devient une date invalide). Cet adaptateur lit le format français tapé au clavier ;
 * le calendrier et l'affichage (fr-FR) ne changent pas.
 */
@Injectable()
export class FrenchDateAdapter extends NativeDateAdapter {
  override parse(value: unknown, parseFormat?: unknown): Date | null {
    if (typeof value === 'string') {
      const match = value.trim().match(/^(\d{1,2})[/.-](\d{1,2})[/.-](\d{4})$/);
      if (match) {
        const [day, month, year] = [Number(match[1]), Number(match[2]), Number(match[3])];
        const date = new Date(year, month - 1, day);
        // 31/02/1941 : refusé au lieu de devenir le 3 mars
        return date.getFullYear() === year && date.getMonth() === month - 1 && date.getDate() === day
          ? date
          : this.invalid();
      }
    }
    return super.parse(value, parseFormat);
  }
}
