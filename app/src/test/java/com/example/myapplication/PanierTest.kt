package com.example.myapplication

import com.example.myapplication.model.CategorieProduit
import com.example.myapplication.model.ModeVente
import com.example.myapplication.model.Panier
import com.example.myapplication.model.Produit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PanierTest {
    private val lait = Produit(codeBarre = "1", nom = "Lait 1 L", prix = 1.5)
    private val biscuits = Produit(codeBarre = "2", nom = "Biscuits", prix = 2.0)

    @Test fun panierDeReferenceVautCinqDinars() {
        val panier = Panier()
        panier.ajouterProduit(lait)
        panier.ajouterProduit(lait)
        panier.ajouterProduit(biscuits)
        assertEquals(2, panier.lignes.size)
        assertEquals(2, panier.lignes.first().quantite)
        assertEquals(5.0, panier.total, 0.0001)
    }

    @Test fun quantiteNulleRetireLaLigne() {
        val panier = Panier()
        panier.ajouterProduit(lait)
        panier.changerQuantite(panier.lignes.first(), 0)
        assertTrue(panier.estVide)
    }

    @Test fun venteALUnitePuisAuPaquet() {
        val panier = Panier()
        panier.ajouterProduit(Produit(codeBarre = "3", nom = "Cigarettes",
            categorie = CategorieProduit.CIGARETTE, prixUnite = 0.4, prixPaquet = 7.5))
        val ligne = panier.lignes.first()
        assertEquals(ModeVente.UNITE, ligne.modeVente)
        assertEquals(0.4, panier.total, 0.0001)
        panier.basculerModeCigarette(ligne)
        assertEquals(7.5, panier.total, 0.0001)
    }
}
