# API Caissty

Base locale : `http://localhost:8787`. Les corps de requête et les réponses sont en JSON.
Sauf mention « public », chaque route demande l'en-tête `Authorization: Bearer <jeton>`.

| Méthode | Route | Accès | Rôle |
| --- | --- | --- | --- |
| GET | `/api/health` | public | État du service |
| GET | `/api/public/site` | public | Formules et contact |
| GET | `/api/public/trends` | public | Produits les plus vendus par région |
| POST | `/api/setup` | public, une seule fois | Créer l'entreprise et le propriétaire |
| POST | `/api/auth/login` | public | Connexion par email |
| POST | `/api/auth/badge` | public | Connexion par badge |
| POST | `/api/auth/logout` | connecté | Révoquer la session |
| GET | `/api/me` | connecté | Utilisateur et formule |
| GET | `/api/profile` | connecté | Profil, magasins, équipe |
| GET | `/api/subscription` | connecté | Formule et échéances |
| POST | `/api/sync/sales` | connecté | Envoyer un lot de ventes |
| GET | `/api/dashboard?days=7` | propriétaire, responsable | Indicateurs sur 1 à 90 jours |
| GET | `/api/employees` | propriétaire, responsable | Lister l'équipe |
| POST | `/api/employees` | propriétaire | Créer un compte |
| POST | `/api/employees/:id/badge` | propriétaire | Créer ou remplacer un badge |
| DELETE | `/api/employees/:id/badge` | propriétaire | Désactiver un badge |
| POST | `/api/shops` | propriétaire | Ajouter un magasin |
| PUT | `/api/shops/:id/location` | propriétaire | Enregistrer la position |
| GET | `/api/shops/:id/trends` | connecté | Produits les plus vendus à 10 km |

## Envoyer une vente

```http
POST /api/sync/sales
Authorization: Bearer <jeton>
Content-Type: application/json

{
  "deviceId": "android-s25",
  "sales": [{
    "id": "7f3c1e52-9a4d-4c1b-8f0e-5a2b6d9c0e11",
    "soldAt": "2026-12-23T12:49:47.000Z",
    "paymentMethod": "CASH",
    "lines": [
      { "barcode": "6190000000012", "productName": "Lait 1 L", "quantity": 2, "unitPrice": 1.5 },
      { "barcode": "6190000000029", "productName": "Biscuits", "quantity": 1, "unitPrice": 2.0 }
    ]
  }]
}
```

Première réponse : `{ "inserted": 1, "duplicates": 0, "acceptedIds": ["7f3c1e52-…"], "serverTime": "…" }`
Même lot renvoyé : `{ "inserted": 0, "duplicates": 1, "acceptedIds": ["7f3c1e52-…"], "serverTime": "…" }`

Le serveur recalcule le total et déduit le magasin et l'employé de la session. Une vente invalide annule le lot entier.

## Codes d'erreur

| Code | Signification |
| --- | --- |
| 400 | Donnée manquante ou invalide |
| 401 | Jeton absent, expiré, ou identifiants incorrects |
| 402 | Aucun abonnement actif |
| 403 | Rôle insuffisant |
| 404 | Route ou ressource introuvable |
| 409 | Configuration déjà faite, ou email déjà utilisé |
| 413 | Requête trop volumineuse |
