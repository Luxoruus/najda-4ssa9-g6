/** Modèles du Patient Service (Nour Sghari) : mêmes champs que les DTO Java du service */

export interface Patient {
  /** Même id que le compte utilisateur (Patient.id = User.id) */
  id: number;
  nom: string;
  prenom: string;
  /** AAAA-MM-JJ */
  dateNaissance: string;
  telephone: string;
  adresse: string;
}

/** Corps de PUT /api/patients/{id} */
export interface PatientRequest {
  nom: string;
  prenom: string;
  dateNaissance: string;
  telephone: string;
  adresse: string;
}

/** Corps de POST /api/patients : l'id est celui du compte créé juste avant */
export interface PatientCreateRequest extends PatientRequest {
  id: number;
}

export interface MedicalRecord {
  id: number;
  patientId: number;
  groupeSanguin: string | null;
  allergies: string | null;
  antecedents: string | null;
  traitements: string | null;
}

/** Corps de PUT /api/patients/{id}/medical-record (tous les champs sont facultatifs) */
export interface MedicalRecordRequest {
  groupeSanguin: string | null;
  allergies: string | null;
  antecedents: string | null;
  traitements: string | null;
}

export interface EmergencyContact {
  id: number;
  patientId: number;
  nom: string;
  telephone: string;
  lien: string;
}

export interface EmergencyContactRequest {
  nom: string;
  telephone: string;
  lien: string;
}

export type AccountRole = 'PATIENT' | 'AMBULANCIER' | 'AIDE';

export interface UserAccount {
  id: number;
  email: string;
  role: AccountRole;
}

export interface UserCreateRequest {
  email: string;
  motDePasse: string;
  role: AccountRole;
}

export const BLOOD_GROUPS = ['A+', 'A-', 'B+', 'B-', 'AB+', 'AB-', 'O+', 'O-'] as const;

/** Même règle que le service : 8 à 15 chiffres, éventuellement précédés de + */
export const PHONE_PATTERN = /^\+?[0-9]{8,15}$/;

/** Suggestions pour le lien d'un contact d'urgence (saisie libre possible) */
export const CONTACT_LINKS = ['Fils', 'Fille', 'Épouse', 'Époux', 'Frère', 'Sœur', 'Petit-fils', 'Petite-fille', 'Voisin', 'Aidant'];

export function fullName(patient: Pick<Patient, 'nom' | 'prenom'>): string {
  return `${patient.prenom} ${patient.nom}`;
}

export function initialsOf(name: string): string {
  return name.split(/\s+/).filter(Boolean).map((part) => part.charAt(0)).join('').slice(0, 2).toUpperCase();
}

/** Âge en années à partir d'une date AAAA-MM-JJ */
export function ageOf(birthDate: string, today = new Date()): number {
  const [year, month, day] = birthDate.split('-').map(Number);
  let age = today.getFullYear() - year;
  if (today.getMonth() + 1 < month || (today.getMonth() + 1 === month && today.getDate() < day)) {
    age--;
  }
  return age;
}

/** Date choisie dans le calendrier → AAAA-MM-JJ (date locale, sans décalage de fuseau) */
export function toIsoDate(date: Date): string {
  const pad = (n: number) => String(n).padStart(2, '0');
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}`;
}

/** AAAA-MM-JJ → Date locale pour le calendrier */
export function fromIsoDate(value: string): Date {
  const [year, month, day] = value.split('-').map(Number);
  return new Date(year, month - 1, day);
}

/**
 * « Pénicilline, arachides » → ['Pénicilline', 'arachides'] (virgules, points-virgules ou retours à la ligne).
 * Une virgule entre deux chiffres est décimale et ne coupe pas : « Bisoprolol 2,5 mg » reste un seul élément.
 */
export function splitList(text: string | null | undefined): string[] {
  return (text ?? '').split(/[;\n]|(?<!\d),|,(?!\d)/).map((item) => item.trim()).filter(Boolean);
}
