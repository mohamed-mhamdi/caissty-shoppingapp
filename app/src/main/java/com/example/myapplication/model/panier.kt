package com.example.myapplication.model

import androidx.compose.runtime.mutableStateListOf

class Panier {
    private val _lignes = mutableStateListOf<LignePanier>()
    val lignes: List<LignePanier> get() = _lignes

    val total: Double
        get() = _lignes.sumOf { it.sousTotal }

    val estVide: Boolean
        get() = _lignes.isEmpty()

    fun ajouterProduit(produit: Produit) {
        val modeParDefaut = if (produit.categorie == CategorieProduit.CIGARETTE)
            ModeVente.UNITE else ModeVente.NORMAL

        val ligneExistante = _lignes.find {
            it.produit.codeBarre == produit.codeBarre && it.modeVente == modeParDefaut
        }

        if (ligneExistante != null) {
            ligneExistante.quantite += 1
        } else {
            _lignes.add(LignePanier(produit, 1, modeParDefaut))
        }
    }

    fun changerQuantite(ligne: LignePanier, nouvelleQuantite: Int) {
        if (nouvelleQuantite <= 0) {
            _lignes.remove(ligne)
        } else {
            // Comme quantite est maintenant un mutableStateOf, 
            // cette modification va immédiatement notifier Compose.
            ligne.quantite = nouvelleQuantite
        }
    }

    fun basculerModeCigarette(ligne: LignePanier) {
        val nouveauMode = if (ligne.modeVente == ModeVente.PAQUET) ModeVente.UNITE else ModeVente.PAQUET
        ligne.modeVente = nouveauMode
        ligne.quantite = 1
    }

    fun supprimerLigne(ligne: LignePanier) {
        _lignes.remove(ligne)
    }

    fun vider() {
        _lignes.clear()
    }
}