package com.example.myapplication.recognition

import com.example.myapplication.model.Produit
import java.text.Normalizer
import kotlin.math.max

data class ProductTextMatch(
    val produit: Produit,
    val confidence: Float
)

data class NamedProduct(val codeBarre: String, val nom: String)
data class NamedProductTextMatch(val product: NamedProduct, val confidence: Float)

/**
 * Matches imperfect OCR output against the products already stored on the phone.
 * It deliberately tolerates missing words and small OCR spelling errors.
 */
object ProductTextMatcher {
    private val ignoredWords = setOf(
        "avec", "sans", "pour", "dans", "produit", "ingredients", "nutrition",
        "valeur", "energie", "fabrique", "poids", "net", "nouveau", "original",
        "the", "and", "with", "from"
    )

    fun findMatches(
        detectedText: String,
        products: List<Produit>,
        limit: Int = 3
    ): List<ProductTextMatch> {
        return findNameMatches(
            detectedText,
            products.map { NamedProduct(it.codeBarre, it.nom) },
            limit
        ).mapNotNull { match ->
            products.firstOrNull { it.codeBarre == match.product.codeBarre }
                ?.let { ProductTextMatch(it, match.confidence) }
        }
    }

    fun findNameMatches(
        detectedText: String,
        products: List<NamedProduct>,
        limit: Int = 8
    ): List<NamedProductTextMatch> {
        val detectedTokens = tokens(detectedText)
        if (detectedTokens.isEmpty()) return emptyList()

        val detectedNumbers = detectedTokens.filter { token -> token.any(Char::isDigit) }.toSet()
        val detectedJoined = detectedTokens.joinToString("")

        return products.asSequence()
            .mapNotNull { product ->
                val productTokens = tokens(product.nom)
                if (productTokens.isEmpty()) return@mapNotNull null

                val tokenCoverage = productTokens.map { productToken ->
                    detectedTokens.maxOfOrNull { detectedToken ->
                        tokenSimilarity(productToken, detectedToken)
                    } ?: 0f
                }.average().toFloat()

                val strongMatches = productTokens.count { productToken ->
                    detectedTokens.any { tokenSimilarity(productToken, it) >= 0.78f }
                }.toFloat() / productTokens.size

                val characterSimilarity = diceCoefficient(
                    productTokens.joinToString(""),
                    detectedJoined
                )

                var score = tokenCoverage * 0.62f +
                    strongMatches * 0.28f +
                    characterSimilarity * 0.10f

                val productNumbers = productTokens
                    .filter { token -> token.any(Char::isDigit) }
                    .toSet()
                if (productNumbers.isNotEmpty() && detectedNumbers.isNotEmpty()) {
                    score = if (productNumbers.any(detectedNumbers::contains)) {
                        score + 0.08f
                    } else {
                        score * 0.82f
                    }
                }

                score = score.coerceIn(0f, 1f)
                if (score >= 0.38f) NamedProductTextMatch(product, score) else null
            }
            .sortedByDescending(NamedProductTextMatch::confidence)
            .take(limit)
            .toList()
    }

    private fun tokens(value: String): List<String> {
        val normalized = Normalizer.normalize(value.lowercase(), Normalizer.Form.NFD)
            .replace("\\p{M}+".toRegex(), "")
            .replace("[^a-z0-9]+".toRegex(), " ")

        return normalized.split(' ')
            .filter { it.length >= 2 && it !in ignoredWords }
            .distinct()
    }

    private fun tokenSimilarity(first: String, second: String): Float {
        if (first == second) return 1f
        if (first.length <= 2 || second.length <= 2) return 0f
        if (first.length >= 4 && (first.contains(second) || second.contains(first))) {
            return 0.86f
        }

        val longest = max(first.length, second.length)
        return 1f - levenshteinDistance(first, second).toFloat() / longest
    }

    private fun levenshteinDistance(first: String, second: String): Int {
        var previous = IntArray(second.length + 1) { it }
        var current = IntArray(second.length + 1)

        first.forEachIndexed { firstIndex, firstChar ->
            current[0] = firstIndex + 1
            second.forEachIndexed { secondIndex, secondChar ->
                val insertion = current[secondIndex] + 1
                val deletion = previous[secondIndex + 1] + 1
                val substitution = previous[secondIndex] + if (firstChar == secondChar) 0 else 1
                current[secondIndex + 1] = minOf(insertion, deletion, substitution)
            }
            val swap = previous
            previous = current
            current = swap
        }
        return previous[second.length]
    }

    private fun diceCoefficient(first: String, second: String): Float {
        if (first == second) return 1f
        if (first.length < 2 || second.length < 2) return 0f

        val firstPairs = first.windowed(2).groupingBy { it }.eachCount().toMutableMap()
        var intersection = 0
        second.windowed(2).forEach { pair ->
            val remaining = firstPairs[pair] ?: 0
            if (remaining > 0) {
                intersection++
                firstPairs[pair] = remaining - 1
            }
        }
        return (2f * intersection) / (first.length - 1 + second.length - 1)
    }
}
