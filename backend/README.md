# Backend local Caissty — prototype

Ce backend fonctionne uniquement sur le PC avec Node.js 24 et SQLite. Il ne nécessite ni serveur payant, ni Docker, ni installation de paquets npm.

## Démonstration rapide

Dans PowerShell :

```powershell
cd backend
npm run demo
npm start
```

Ouvrir ensuite [http://localhost:8787](http://localhost:8787).

Compte de démonstration propriétaire :

- email : `boss@caissty.local`
- mot de passe : `CaisstyDemo2026!`

Ce compte possède une formule Pro active et plusieurs échéances mensuelles fictives.

Compte sans abonnement pour tester le verrouillage :

- email : `visitor@caissty.local`
- mot de passe : `CaisstyDemo2026!`

Le compte est uniquement destiné à une démonstration locale. Il faut créer un vrai mot de passe avant toute mise en ligne.

## Première configuration sans données de démonstration

Exécuter directement :

```powershell
npm start
```

La page web affiche un formulaire pour créer l'entreprise, le premier magasin et le compte propriétaire.

## Connexion depuis le téléphone

1. Le PC et le téléphone doivent utiliser le même Wi-Fi.
2. Dans PowerShell, exécuter `ipconfig` et relever l'adresse IPv4 Wi-Fi du PC, par exemple `192.168.1.20`.
3. Le téléphone utilisera `http://192.168.1.20:8787` comme adresse du backend.
4. Si Windows affiche une demande de pare-feu, autoriser uniquement le réseau privé.

Ne pas ouvrir le port 8787 sur Internet. Ce prototype utilise HTTP sur le réseau local ; la future version hébergée devra utiliser HTTPS.

## Données et sauvegarde

La base est enregistrée dans `backend/data/caissty.db`. Pour effectuer une sauvegarde, arrêter le backend puis copier le dossier `backend/data` sur un support sûr.

La base locale est ignorée par Git afin qu'aucune vente ou aucun mot de passe ne soit envoyé sur GitHub.

## API disponible

- `GET /api/health`
- `GET /api/public/site`
- `POST /api/setup`
- `POST /api/auth/login`
- `POST /api/auth/logout`
- `GET /api/me`
- `GET /api/subscription`
- `GET/POST /api/employees`
- `POST /api/sync/sales`
- `GET /api/dashboard?days=7`

La synchronisation accepte jusqu'à 100 ventes par lot. L'identifiant de vente fourni par le téléphone est idempotent : renvoyer le même lot ne crée pas de doublon.

Le tableau de bord vérifie également l'abonnement côté serveur. Masquer les cartes dans le navigateur ne constitue donc pas la seule protection : un compte inactif reçoit une réponse HTTP `402` lorsqu'il tente de lire les statistiques.

## Coordonnées affichées sur le site

Le numéro et l'email sont configurables au démarrage :

```powershell
$env:CAISSTY_CONTACT_PHONE="+216 12 345 678"
$env:CAISSTY_CONTACT_EMAIL="contact@votre-domaine.tn"
npm start
```

Sans cette configuration, le site affiche des coordonnées temporaires qu'il faut remplacer avant une présentation publique.

## Tests

```powershell
npm test
```

Les tests créent une base temporaire, vérifient les rôles, synchronisent une vente deux fois et confirment que le tableau de bord ne contient qu'une vente.
