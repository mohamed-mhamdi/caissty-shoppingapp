# Plan de mise en œuvre - Intégration du nouveau catalogue de produits

Le catalogue de produits (CSV + images) a été fourni dans un nouveau dossier `catalog_assets_pret_a_copier`. Nous allons mettre à jour l'application pour utiliser ces nouvelles données à la place de l'ancienne structure.

## User Review Required

> [!IMPORTANT]
> - L'application pointera désormais vers `assets/catalog/catalog_assets_pret_a_copier/`.
> - Pour que le nouveau catalogue soit pris en compte, il faudra peut-être vider le cache de l'application ou réinstaller l'app, car l'import ne se fait que si la table `catalog_produits` est vide.
> - **Question :** Souhaitez-vous que j'ajoute un mécanisme pour forcer la mise à jour du catalogue si le fichier source change ?

## Proposed Changes

### Repository

#### [MODIFY] [CatalogRepository.kt](file:///C:/Users/Mohammed/AndroidStudioProjects/MyApplication/app/src/main/java/com/example/myapplication/repository/CatalogRepository.kt)
- Mettre à jour les constantes de chemin pour pointer vers le nouveau dossier :
    - `DOSSIER_ASSETS` : `"catalog/catalog_assets_pret_a_copier"`
    - `CSV_ASSET` : `"$DOSSIER_ASSETS/catalog.csv"`
    - `DOSSIER_IMAGES` : `"$DOSSIER_ASSETS/images"`
- Optimiser `chargerImage` pour éviter de lister les fichiers à chaque appel (utiliser une mise en cache ou vérifier directement l'existence).

## Verification Plan

### Automated Tests
- Exécuter `./gradlew assembleDebug` pour vérifier la compilation.

### Manual Verification
- Scanner un produit présent dans le nouveau `catalog.csv` (ex: `6194007804830`) et vérifier que le nom ("Boisson au jus banane berries...") et l'image s'affichent automatiquement dans l'écran d'ajout.
