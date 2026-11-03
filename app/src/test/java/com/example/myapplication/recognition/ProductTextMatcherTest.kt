package com.example.myapplication.recognition

import com.example.myapplication.model.Produit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ProductTextMatcherTest {
    @Test
    fun matchesProductWhenOcrTextHasMissingLettersAndExtraPackagingText() {
        val products = listOf(
            Produit(codeBarre = "1", nom = "Délice Lait demi-écrémé 1L"),
            Produit(codeBarre = "2", nom = "Coca Cola Zero 1L"),
            Produit(codeBarre = "3", nom = "Spaghetti Randa 500g")
        )

        val matches = ProductTextMatcher.findMatches(
            detectedText = "DEL CE LAIT DEMI ECREME valeur nutritionnelle 1L",
            products = products
        )

        assertTrue(matches.isNotEmpty())
        assertEquals("1", matches.first().produit.codeBarre)
        assertTrue(matches.first().confidence >= 0.55f)
    }
}
