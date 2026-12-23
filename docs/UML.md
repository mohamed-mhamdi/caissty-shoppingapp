# Diagrammes UML

## Classes principales

```mermaid
classDiagram
  Panier "1" *-- "0..*" LignePanier
  LignePanier --> "1" Produit
  VenteEntity "1" *-- "1..*" VenteDetailEntity
  Client "1" *-- "0..*" CreditMovement
  CreditMovement --> "0..1" VenteEntity
  class Panier {
    +total Double
    +ajouterProduit()
    +vider()
  }
  class LignePanier {
    +quantite Int
    +modeVente ModeVente
  }
  class Produit {
    +codeBarre String
    +nom String
    +prix Double
    +stockActuel Int
  }
  class VenteEntity {
    +total Double
    +modePaiement String
    +syncId String
    +synced Boolean
  }
  class VenteDetailEntity {
    +nomProduit String
    +quantite Int
    +prixVenteUnitaire Double
  }
  class Client {
    +name String
    +balance Long
  }
  class CreditMovement {
    +amount Long
    +saleId Long
  }
  class CashClosing {
    +opening Long
    +sales Long
    +repayments Long
    +counted Long
    +difference Long
  }
```

## Encaissement

```mermaid
sequenceDiagram
  actor C as Caissier
  participant V as CaisseViewModel
  participant R as CommerceRepository
  participant D as Room
  C->>V: encaisser(client, montant reçu)
  V->>V: montant reçu ≥ total ?
  V->>R: saveSale(vente, lignes)
  rect rgb(227, 238, 229)
    R->>D: caisse ouverte ?
    R->>D: insérer la vente et ses lignes
    R->>D: diminuer le stock
    R->>D: augmenter le crédit (si kridi)
  end
  R-->>V: identifiant de la vente
  V-->>C: panier vidé, vente confirmée
```

## Synchronisation

```mermaid
sequenceDiagram
  participant D as Room
  participant S as SalesSync
  participant A as API Node.js
  participant B as SQLite
  loop toutes les 15 secondes, application ouverte
    S->>D: jusqu'à 25 ventes en attente
    S->>A: POST /api/sync/sales
    A->>B: INSERT OR IGNORE, dans une transaction
    A-->>S: acceptedIds
    S->>D: marquer synced = 1
  end
```
