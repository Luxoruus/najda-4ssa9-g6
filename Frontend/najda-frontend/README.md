# Najda — Frontend Angular

Application Angular unique de la plateforme Najda, avec **un espace par rôle** (dossier technique, section 3).

**Stack :** Angular 21 (composants standalone, signals) · Angular Material 3 (thème rouge Najda) · Chart.js · polices intégrées (fonctionne sans Google Fonts)

## Lancement

**Prérequis :** Node.js 20+ et npm.

```
cd Frontend/najda-frontend
npm install
npm start
```

L'application tourne sur **http://localhost:4200**.

Les appels `/api/v1/...` sont redirigés par `proxy.conf.json`. Pour l'instant, la cible est le Health Monitoring Service (port 8082). Quand l'API Gateway sera prête, il suffira de remplacer la cible par `http://localhost:8080`.

## Structure

```
src/app/
├── core/
│   ├── layout/          # barre du haut + menu par rôle (navigation.ts)
│   └── services/        # patient sélectionné, messages (snackbar)
├── shared/              # composants réutilisables (line-chart)
└── features/
    ├── health-monitoring/   # Samar Zeidi
    │   ├── data/            # modèles + appels API
    │   ├── components/      # vital-card
    │   └── pages/           # signes vitaux, alertes, appareils, seuils, SOS
    ├── patient/             # Nour Sghari
    │   ├── data/            # modèles + appels API (Patient Service)
    │   ├── components/      # formulaire patient, saisie des dates JJ/MM/AAAA
    │   └── pages/           # liste des patients, dossier patient
    └── placeholder/         # pages provisoires des autres espaces
```

## Espaces et écrans

| Espace (rôle Keycloak) | Route | Écran | Responsable |
|---|---|---|---|
| Personne âgée (ELDER) | `/senior/sos` | Bouton SOS | Samar Zeidi |
| Famille (FAMILY) | `/famille/signes-vitaux` | Signes vitaux en direct (graphiques, seuils, alertes) | Samar Zeidi |
| Famille (FAMILY) | `/famille/alertes` | Historique des alertes | Samar Zeidi |
| Famille (FAMILY) | `/famille/mon-proche` | Fiche, dossier médical et contacts d'urgence de son proche (consultation) | Nour Sghari |
| Opérateur (OPERATOR) | `/operateur` | à développer | Khouloud Sagar |
| Opérateur (OPERATOR) | `/operateur/patients` | Patients et dossiers médicaux (consultation) | Nour Sghari |
| Ambulancier (PARAMEDIC) | `/ambulancier` | à développer | Meriem Gadrib |
| Hôpital (HOSPITAL) | `/hopital` | à développer | Farah Abidi |
| Admin (ADMIN) | `/admin/appareils` | Appareils + simulateur de montre | Samar Zeidi |
| Admin (ADMIN) | `/admin/seuils` | Seuils vitaux d'un patient | Samar Zeidi |
| Admin (ADMIN) | `/admin/patients` | Patients : recherche, création (compte + fiche), modification, suppression ; dossier médical et contacts d'urgence | Nour Sghari |

## Captures — écrans Patient (Nour Sghari)

Avec les données de démonstration du Patient Service (patients 1 à 3).

**Admin > Patients** : recherche, création, suppression
![Liste des patients](../../Documentation/Captures/patient-service/frontend-01-patients.png)

**Dossier patient** : identité, dossier médical et contacts d'urgence
![Dossier patient](../../Documentation/Captures/patient-service/frontend-02-dossier-patient.png)

**Famille > Mon proche** : consultation seule
![Mon proche](../../Documentation/Captures/patient-service/frontend-03-mon-proche.png)

**Nouveau patient** : le compte puis la fiche avec le même numéro
![Nouveau patient](../../Documentation/Captures/patient-service/frontend-04-nouveau-patient.png)

## Ajouter ses écrans (pour chaque membre)

1. Créer son dossier `src/app/features/<mon-service>/` (même organisation : `data/`, `components/`, `pages/`).
2. Déclarer ses routes dans `<mon-service>.routes.ts`, puis les brancher dans `app.routes.ts` à la place du `Placeholder`.
3. Ajouter ses liens dans `core/layout/navigation.ts`.
4. Utiliser Angular Material et les variables de couleur de `styles.scss` (`--najda-danger`, `--najda-ok`…) pour garder le même design.

## À venir

- Connexion Keycloak et guards par rôle
- Passage par l'API Gateway
- Liste des patients depuis le Patient Service (en attendant, le patient se choisit dans la barre du haut)
