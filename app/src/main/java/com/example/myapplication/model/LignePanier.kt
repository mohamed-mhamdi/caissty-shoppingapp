package com.example.myapplication.model

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

class LignePanier(
    val produit: Produit,
    initialQuantite: Int = 1,
    initialModeVente: ModeVente = ModeVente.NORMAL
) {
    var quantite by mutableStateOf(initialQuantite)
    var modeVente by mutableStateOf(initialModeVente)

    // Le prix unitaire dépend du mode de vente (surtout pour les cigarettes)
    val prixUnitaire: Double
        get() = when (modeVente) {
            ModeVente.NORMAL -> produit.prix
            ModeVente.UNITE -> produit.prixUnite
            ModeVente.PAQUET -> produit.prixPaquet
        }

    val sousTotal: Double
        get() = prixUnitaire * quantite
}

enum class ModeVente {
    NORMAL,   // produit classique
    UNITE,    // cigarette vendue à l'unité
    PAQUET    // cigarette vendue en paquet entier
}