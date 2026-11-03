package com.example.myapplication.recognition

import android.content.Context
import android.graphics.Bitmap
import com.example.myapplication.repository.CatalogRepository
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.coroutines.suspendCoroutine

data class RecognizedProduct(
    val codeBarre: String,
    val nom: String,
    val photo: Bitmap?,
    val confidence: Float,
    val method: String
)

data class ProductRecognitionResult(
    val candidates: List<RecognizedProduct>,
    val detectedText: String,
    val elapsedMillis: Long,
    val catalogSize: Int
)

/** Combine OCR and image similarity. Everything runs locally on the phone. */
class ProductRecognitionEngine(
    context: Context,
    private val catalogRepository: CatalogRepository
) {
    private val visualMatcher = VisualProductMatcher(context)
    private val textRecognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)

    suspend fun recognize(bitmap: Bitmap): ProductRecognitionResult = coroutineScope {
        val started = System.currentTimeMillis()
        val visualDeferred = async { runCatching { visualMatcher.findMatches(bitmap) }.getOrDefault(emptyList()) }
        val textDeferred = async { runCatching { recognizeText(bitmap) }.getOrDefault("") }
        val visual = visualDeferred.await()
        val detectedText = textDeferred.await()

        catalogRepository.importerSiNecessaire()
        val catalog = catalogRepository.tousLesProduits()
        val byCode = catalog.associateBy { it.codeBarre }
        val textMatches = ProductTextMatcher.findNameMatches(
            detectedText,
            catalog.map { NamedProduct(it.codeBarre, it.nom) }
        )
        val visualByCode = visual.associate { it.codeBarre to it.similarity.coerceAtLeast(0f) }
        val textByCode = textMatches.associate { it.product.codeBarre to it.confidence }

        val ranked = (visualByCode.keys + textByCode.keys).mapNotNull { code ->
            val product = byCode[code] ?: return@mapNotNull null
            val imageScore = visualByCode[code]
            val textScore = textByCode[code]
            val combined = when {
                imageScore != null && textScore != null ->
                    (imageScore * 0.58f + textScore * 0.42f + 0.06f).coerceAtMost(1f)
                textScore != null -> textScore * 0.92f
                imageScore != null -> imageScore * 0.86f
                else -> 0f
            }
            val method = when {
                imageScore != null && textScore != null -> "image + texte"
                textScore != null -> "texte"
                else -> "image"
            }
            Triple(product, combined, method)
        }.sortedByDescending { it.second }.take(3)

        val candidates = ranked.map { (product, confidence, method) ->
            RecognizedProduct(
                codeBarre = product.codeBarre,
                nom = product.nom,
                photo = if (product.hasImage) catalogRepository.chargerPhoto(product.codeBarre) else null,
                confidence = confidence,
                method = method
            )
        }
        ProductRecognitionResult(
            candidates,
            detectedText.replace('\n', ' ').trim(),
            System.currentTimeMillis() - started,
            catalog.size
        )
    }

    fun close() {
        textRecognizer.close()
        visualMatcher.close()
    }

    private suspend fun recognizeText(bitmap: Bitmap): String = suspendCoroutine { continuation ->
        textRecognizer.process(InputImage.fromBitmap(bitmap, 0))
            .addOnSuccessListener { continuation.resume(it.text) }
            .addOnFailureListener { continuation.resumeWithException(it) }
    }
}
