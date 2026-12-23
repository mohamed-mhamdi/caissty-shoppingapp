# Caissty

**La caisse, le kridi et la clôture dans un téléphone Android.**

Caissty aide les commerces de proximité à encaisser, à suivre le crédit de leurs clients et à fermer leur caisse sans écart inexpliqué. L'application vend sans Internet, puis synchronise les ventes vers un backend qui alimente le tableau de bord du propriétaire.

Projet mobile, SUP'COM INDP2B, 2026. Encadrante : Dr. Nesrine Zaghdoud.
Équipe : Mohamed Mhamdi, Elyes Bouzid, Khalil Debibi, Mohamed Ali Lourimi.

## Essayer en deux minutes

1. Installer l'APK remis avec le projet sur un téléphone Android 10 ou plus.
2. Sur l'écran de connexion, toucher **Essayer sans compte (mode démo)**.

Le mode démo prépare quatre produits et fonctionne sans serveur.

## Fonctionnalités

| Domaine | Ce que fait l'application |
| --- | --- |
| Caisse | Scan de code-barres, recherche, saisie du code, panier, espèces reçues et monnaie à rendre |
| Kridi | Fiche client, vente à crédit, remboursement en espèces, solde et mouvements |
| Clôture | Espèces attendues et comptées, écart, motif obligatoire, journée verrouillée |
| Produits | Prix, prix d'achat, stock, vente à l'unité ou au paquet |
| Reconnaissance | Lecture d'étiquette (ML Kit) et similarité d'image (MobileNet V3), sur le téléphone |
| Suivi | Historique, statistiques du jour, export CSV |
| Équipe | Comptes propriétaire, responsable et caissier, connexion par badge |
| Synchronisation | Envoi des ventes par lots, sans doublon en cas de renvoi |

## Architecture

```mermaid
flowchart LR
  subgraph Telephone["Téléphone Android"]
    UI[Écrans Compose] --> VM[ViewModel] --> R[Repositories] --> DB[(Room / SQLite)]
    S[SalesSync] --> DB
  end
  subgraph Serveur["Backend Node.js"]
    API[server.mjs] --> SQL[(SQLite)]
    API --- SEC[security.mjs]
    WEB[Portail web] --> API
  end
  S -- "JSON, jeton Bearer" --> API
```

La vente est d'abord enregistrée dans Room, dans une seule transaction. Le réseau n'intervient qu'ensuite.

| Partie | Technologies |
| --- | --- |
| Frontend | Kotlin, Jetpack Compose, ViewModel, coroutines, Hilt |
| Données locales | Room (SQLite), préférences chiffrées |
| Vision | CameraX, ML Kit, MediaPipe avec MobileNet V3 |
| Communication | Retrofit, OkHttp, JSON |
| Backend | Node.js 24 et SQLite, sans paquet npm externe |

```
app/       application Android
backend/   API, base SQLite, portail web et tests
tools/     génération de l'index de reconnaissance visuelle
docs/      API et diagrammes UML
```

## Installer et lancer le backend

Prérequis : [Node.js 24](https://nodejs.org) ou plus.

```powershell
cd backend
npm run demo     # crée une boutique fictive avec 14 jours de ventes
npm start        # http://localhost:8787
```

Comptes de démonstration, mot de passe `CaisstyDemo2026!` :

| Email | Rôle |
| --- | --- |
| `boss@caissty.local` | Propriétaire, formule Pro active |
| `cashier@caissty.local` | Caissière |
| `visitor@caissty.local` | Propriétaire sans abonnement (réponse 402) |

Ces comptes sont fictifs et réservés à une démonstration locale. Le détail se trouve dans [backend/README.md](backend/README.md).

## Installer et lancer le frontend

Prérequis : Android Studio compatible avec Android Gradle Plugin 9.3, un appareil Android 10 (API 29) ou plus. L'APK contient les bibliothèques ARM : un téléphone réel est recommandé, surtout pour la caméra.

1. Ouvrir la racine du dépôt dans Android Studio et attendre la synchronisation Gradle.
2. Choisir l'appareil, puis **Run**.

En ligne de commande :

```powershell
.\gradlew.bat assembleDebug
```

L'APK est créé dans `app/build/outputs/apk/debug/`.

### Relier le téléphone au backend

1. Connecter le PC et le téléphone au même Wi-Fi.
2. Relever l'adresse IPv4 du PC avec `ipconfig`.
3. Dans l'écran de connexion, saisir `http://ADRESSE_IPV4:8787`, puis un compte de démonstration.
4. Si Windows le demande, autoriser Node.js sur le réseau privé.

Le HTTP est autorisé dans la variante `debug` seulement. Une mise en production demande HTTPS.

## API

| Méthode | Route | Rôle |
| --- | --- | --- |
| POST | `/api/auth/login` | Ouvrir une session |
| POST | `/api/auth/badge` | Se connecter avec un badge |
| POST | `/api/sync/sales` | Envoyer 1 à 100 ventes |
| GET | `/api/dashboard?days=7` | Indicateurs, propriétaire ou responsable |
| POST | `/api/employees` | Créer un compte, propriétaire |

La liste complète, avec exemples et codes d'erreur, est dans [docs/API.md](docs/API.md).

## Tests

```powershell
cd backend
npm test                                  # 8 tests : rôles, jetons, erreurs, doublons, transactions

cd ..
.\gradlew.bat testDebugUnitTest           # montants, clôture, panier, texte d'étiquette
.\gradlew.bat connectedDebugAndroidTest   # vente, crédit et clôture avec Room, sur un appareil
```

## Limites connues

- Le backend est un prototype pour réseau local. Il n'est pas prévu pour être exposé sur Internet.
- La synchronisation fonctionne quand l'application est ouverte.
- Les abonnements illustrent le contrôle d'accès. Aucun paiement réel n'est traité.
- Le catalogue de reconnaissance contient des noms et photos de produits collectés sur un site marchand pour un usage pédagogique. Il doit être remplacé avant toute exploitation commerciale.
