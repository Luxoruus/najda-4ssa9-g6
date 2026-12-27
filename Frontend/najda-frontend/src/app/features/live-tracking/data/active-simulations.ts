import { Injectable } from '@angular/core';

import { SimulationRequest } from './tracking.models';

/** Paramètres d'une simulation lancée depuis l'interface, pour la relancer depuis un autre point */
export type SimulationPlan = Omit<SimulationRequest, 'origin'>;

/**
 * Simulations lancées depuis l'interface, conservées d'une page à l'autre. Le service termine une
 * simulation sans prévenir : une entrée n'est « en cours » que si l'arrêt répond `stopped: true`.
 */
@Injectable({ providedIn: 'root' })
export class ActiveSimulations {
  private readonly plans = new Map<string, SimulationPlan>();

  get(ambulanceId: string): SimulationPlan | undefined {
    return this.plans.get(ambulanceId);
  }

  set(plan: SimulationPlan): void {
    this.plans.set(plan.ambulanceId, plan);
  }

  delete(ambulanceId: string): void {
    this.plans.delete(ambulanceId);
  }
}
