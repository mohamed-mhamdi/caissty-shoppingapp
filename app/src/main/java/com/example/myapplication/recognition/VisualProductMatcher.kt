package com.example.myapplication.recognition

import android.content.Context
import android.graphics.Bitmap
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.vision.imageembedder.ImageEmbedder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import kotlin.math.sqrt

data class VisualProductMatch(
    val codeBarre: String,
    val similarity: Float
)

/** Recherche locale par similarite d'image dans l'index livre avec l'APK. */
class VisualProductMatcher(private val context: Context) {
    private data class Entry(val code: String, val vector: ByteArray, val norm: Float)

    companion object {
        private const val MODEL = "models/mobilenet_v3_small.tflite"
        private const val INDEX = "catalog/catalog_assets_pret_a_copier/visual_index.bin"
    }

    private val mutex = Mutex()
    private val entries: List<Entry> by lazy(LazyThreadSafetyMode.SYNCHRONIZED) { loadIndex() }
    @Volatile private var embedderInstance: ImageEmbedder? = null
    private fun getEmbedder(): ImageEmbedder = embedderInstance ?: synchronized(this) {
        embedderInstance ?: run {
        val baseOptions = BaseOptions.builder().setModelAssetPath(MODEL).build()
        val options = ImageEmbedder.ImageEmbedderOptions.builder()
            .setBaseOptions(baseOptions)
            .setQuantize(true)
            .build()
        ImageEmbedder.createFromOptions(context, options).also { embedderInstance = it }
        }
    }

    suspend fun findMatches(bitmap: Bitmap, limit: Int = 8): List<VisualProductMatch> =
        withContext(Dispatchers.Default) {
            mutex.withLock {
                val result = getEmbedder().embed(BitmapImageBuilder(bitmap).build())
                val embedding = result.embeddingResult().embeddings().firstOrNull()
                    ?: return@withLock emptyList()
                val query = embedding.quantizedEmbedding()
                if (query.isEmpty()) return@withLock emptyList()
                val queryNorm = centeredNorm(query)
                if (queryNorm == 0f) return@withLock emptyList()

                entries.asSequence()
                    .map { entry ->
                        VisualProductMatch(
                            entry.code,
                            cosine(query, queryNorm, entry.vector, entry.norm)
                        )
                    }
                    .sortedByDescending(VisualProductMatch::similarity)
                    .take(limit)
                    .toList()
            }
        }

    fun close() {
        embedderInstance?.close()
        embedderInstance = null
    }

    private fun loadIndex(): List<Entry> {
        BufferedInputStream(context.assets.open(INDEX)).use { input ->
            val magic = ByteArray(4).also { input.readExactly(it) }
            require(magic.contentEquals(byteArrayOf('C'.code.toByte(), 'V'.code.toByte(), 'I'.code.toByte(), 'X'.code.toByte())))
            val version = input.readU16LE()
            val dimension = input.readU16LE()
            val count = input.readI32LE()
            require(version == 1 && dimension > 0 && count > 0)

            return List(count) {
                val codeSize = input.readU16LE()
                val code = ByteArray(codeSize).also { input.readExactly(it) }.toString(Charsets.UTF_8)
                val vector = ByteArray(dimension).also { input.readExactly(it) }
                Entry(code, vector, centeredNorm(vector))
            }
        }
    }

    private fun cosine(a: ByteArray, aNorm: Float, b: ByteArray, bNorm: Float): Float {
        if (a.size != b.size || bNorm == 0f) return -1f
        var dot = 0L
        for (index in a.indices) {
            dot += centered(a[index]) * centered(b[index])
        }
        return (dot / (aNorm * bNorm)).coerceIn(-1f, 1f)
    }

    private fun centeredNorm(vector: ByteArray): Float {
        var squares = 0L
        vector.forEach { value ->
            val centered = centered(value)
            squares += centered * centered
        }
        return sqrt(squares.toDouble()).toFloat()
    }

    private fun centered(value: Byte): Int = (value.toInt() and 0xff) - 128

    private fun BufferedInputStream.readExactly(target: ByteArray) {
        var offset = 0
        while (offset < target.size) {
            val read = read(target, offset, target.size - offset)
            check(read >= 0) { "Index visuel incomplet" }
            offset += read
        }
    }

    private fun BufferedInputStream.readU16LE(): Int {
        val low = read()
        val high = read()
        check(low >= 0 && high >= 0)
        return low or (high shl 8)
    }

    private fun BufferedInputStream.readI32LE(): Int {
        val b0 = read()
        val b1 = read()
        val b2 = read()
        val b3 = read()
        check(b0 >= 0 && b1 >= 0 && b2 >= 0 && b3 >= 0)
        return b0 or (b1 shl 8) or (b2 shl 16) or (b3 shl 24)
    }
}
