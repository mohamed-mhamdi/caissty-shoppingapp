# Plan de mise en œuvre - Correction du blocage de l'authentification (OfflineGrace)

Le problème vient de la persistance des données dans `EncryptedSharedPreferences`. Même après désinstallation, Android restaure les préférences via sa fonction de sauvegarde automatique (`allowBackup="true"`). De plus, la méthode `logout` ne supprimait que le token JWT, laissant la date de synchronisation (`lastSyncTime`) intacte. En cas d'erreur réseau (ex: serveur injoignable), l'application basculait en mode "Offline Grace" au lieu de redemander la connexion.

## User Review Required

> [!IMPORTANT]
> - J'ai désactivé `android:allowBackup` dans le `AndroidManifest.xml` pour garantir qu'une désinstallation nettoie réellement toutes les données locales.
> - J'ai ajouté une méthode `clearAll()` dans le `TokenManager` pour vider à la fois le token et la date de synchro.
> - J'ai ajouté une option de déconnexion dans le menu latéral pour faciliter vos tests sans avoir à désinstaller l'application.

## Proposed Changes

### Configuration du Manifeste

#### [MODIFY] [AndroidManifest.xml](file:///C:/Users/Mohammed/AndroidStudioProjects/MyApplication/app/src/main/AndroidManifest.xml)
- Passer `android:allowBackup` à `false`.

### Couche Données (Local & Repository)

#### [MODIFY] [TokenManager.kt](file:///C:/Users/Mohammed/AndroidStudioProjects/MyApplication/app/src/main/java/com/example/myapplication/data/local/TokenManager.kt)
- Ajouter `clearAll()` qui fait un `prefs.edit().clear().apply()`.

#### [MODIFY] [AuthRepositoryImpl.kt](file:///C:/Users/Mohammed/AndroidStudioProjects/MyApplication/app/src/main/java/com/example/myapplication/data/repository/AuthRepositoryImpl.kt)
- Mettre à jour `logout()` pour appeler `tokenManager.clearAll()`.

### Couche Présentation (ViewModel & UI)

#### [MODIFY] [AuthViewModel.kt](file:///C:/Users/Mohammed/AndroidStudioProjects/MyApplication/app/src/main/java/com/example/myapplication/presentation/auth/AuthViewModel.kt)
- Ajouter la méthode `logout()` qui appelle le `LogoutUseCase`.

#### [MODIFY] [MainActivity.kt](file:///C:/Users/Mohammed/AndroidStudioProjects/MyApplication/app/src/main/java/com/example/myapplication/MainActivity.kt)
- Dans le menu latéral (Navigation Drawer), ajouter un bouton "Se déconnecter" qui appelle `authViewModel.logout()`.
- S'assurer que le bouton de déconnexion dans l'écran de blocage (`SubscriptionBlockingScreen`) appelle également `authViewModel.logout()`.

## Verification Plan

### Tests manuels
1. **Test de Déconnexion** : Utiliser le bouton "Se déconnecter" dans le menu et vérifier que l'écran `LoginScreen` réapparaît immédiatement.
2. **Test de Désinstallation** : Désinstaller et réinstaller l'application. L'écran de login devrait s'afficher systématiquement.
3. **Test d'Erreur Réseau** : Simuler une déconnexion serveur (changer l'URL par une fausse). Si l'utilisateur vient de se déconnecter (session vide), l'app doit rester sur `LoginScreen` et ne pas passer en `OfflineGrace`.
