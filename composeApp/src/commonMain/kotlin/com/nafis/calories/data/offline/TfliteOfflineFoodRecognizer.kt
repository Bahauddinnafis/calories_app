package com.nafis.calories.data.offline

import co.touchlab.kermit.Logger
import com.nafis.calories.core.serialization.AppJson
import com.nafis.calories.domain.model.FoodPrediction
import com.nafis.calories.domain.repository.OfflineFoodRecognizer
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.coroutines.cancellation.CancellationException
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.roundToInt

fun interface FoodImageClassifier {
    fun classify(modelUri: String, jpegImage: ByteArray): FloatArray
}

class TfliteOfflineFoodRecognizer(
    private val classifier: FoodImageClassifier,
    private val modelUri: () -> String,
    private val readLabels: suspend () -> ByteArray,
    private val inferenceDispatcher: CoroutineDispatcher = Dispatchers.Default.limitedParallelism(1)
) : OfflineFoodRecognizer {

    private val log = Logger.withTag("OfflineRecognizer")
    private val mutex = Mutex()
    private var labels: List<String>? = null

    override val isAvailable: Boolean = true

    override suspend fun recognize(jpegImage: ByteArray): List<FoodPrediction> = try {
        val labels = labels()
        val scores = withContext(inferenceDispatcher) { classifier.classify(modelUri(), jpegImage) }
        check(scores.size == labels.size) { "Model returned ${scores.size} scores for ${labels.size} labels" }
        labels.zip(scores.asProbabilities()) { label, score -> FoodPrediction(label, score) }
            .also { predictions -> log.i { "Top predictions: ${predictions.describeTop()}" } }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        log.e(e) { "Offline recognition failed" }
        throw e
    }

    private suspend fun labels(): List<String> = mutex.withLock {
        labels ?: AppJson.decodeFromString<List<String>>(readLabels().decodeToString()).also { labels = it }
    }

    private fun List<FoodPrediction>.describeTop(): String =
        sortedByDescending { it.confidence }.take(TOP_PREDICTIONS_LOGGED)
            .joinToString { "${it.label}=${(it.confidence * 100).roundToInt()}%" }

    private fun FloatArray.asProbabilities(): List<Double> {
        val values = map { it.toDouble() }
        val isDistribution = values.all { it in 0.0..1.0 } && abs(values.sum() - 1.0) <= PROBABILITY_SUM_TOLERANCE
        if (isDistribution) return values
        val max = values.max()
        val exponents = values.map { exp(it - max) }
        val total = exponents.sum()
        return exponents.map { it / total }
    }

    private companion object {
        const val PROBABILITY_SUM_TOLERANCE = 0.05
        const val TOP_PREDICTIONS_LOGGED = 3
    }
}