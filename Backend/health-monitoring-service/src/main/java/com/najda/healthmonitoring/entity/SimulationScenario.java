package com.najda.healthmonitoring.entity;

/** Scénarios du simulateur de montre */
public enum SimulationScenario {
    /** Constantes normales */
    NORMAL,
    /** Une chute (accélération > 3 g) au premier envoi, puis des constantes normales */
    FALL,
    /** SpO2 entre 85 et 89 % à chaque envoi (anomalie après 3 mesures) */
    LOW_SPO2,
    /** Pouls entre 130 et 150 bpm à chaque envoi (anomalie après 3 mesures) */
    HIGH_HEART_RATE
}
