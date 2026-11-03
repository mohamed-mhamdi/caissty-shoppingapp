# Caissty Shopping App

Application Android de caisse et de gestion de produits, conçue pour fonctionner sur téléphone et hors connexion.

## Organisation des versions

| Branche | Contenu | État |
| --- | --- | --- |
| `main` | Version 1.0 stable | Conservée comme base stable |
| `phase-1-offline-ocr` | Interface téléphone, scan code-barres et reconnaissance OCR hors ligne | Archive testable de la phase 1 |
| `phase-2-visual-ai` | OCR + reconnaissance visuelle MobileNet V3 + catalogue local | Développement actuel |
| `version-3.0` | Même développement actuel, conservé pour compatibilité avec les liens existants | Branche historique active |

## Phase 2

La reconnaissance d'un produit fonctionne sans Internet :

- lecture du code-barres en continu ;
- OCR de l'étiquette à la demande ;
- empreinte visuelle calculée localement avec MobileNet V3 Small ;
- comparaison avec un index quantifié de 1 752 photos ;
- fusion des résultats texte et image, puis affichage des trois meilleures propositions.

Le modèle et l'index sont inclus dans l'APK. Le script reproductible de génération de l'index se trouve dans `tools/generate_visual_index.py`.

## Compilation

Ouvrir le dossier dans Android Studio, laisser Gradle synchroniser le projet, puis construire la variante `debug`.

```powershell
.\gradlew.bat testDebugUnitTest assembleDebug
```

L'APK généré se trouve dans `app/build/outputs/apk/debug/`.

## Backend local de démonstration

Le dossier `backend/` contient le prototype cloud qui fonctionne entièrement sur un PC Windows avec Node.js et SQLite : comptes propriétaire/caissier, synchronisation des ventes et tableau de bord web.

Voir [backend/README.md](backend/README.md) pour le démarrage et la connexion du téléphone sur le même Wi-Fi.
