package com.nafis.calories.data.offline

import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class TfliteOfflineFoodRecognizerTest {

    private fun TestScope.recognizer(vararg scores: Float) = TfliteOfflineFoodRecognizer(
        classifier = { _, _ -> scores },
        modelUri = { "model.tflite" },
        readLabels = { """["Rawon", "Sate", "Soto"]""".encodeToByteArray() },
        inferenceDispatcher = StandardTestDispatcher(testScheduler)
    )

    @Test
    fun scoresArePairedWithLabels() = runTest {
        val predictions = recognizer(0.1f, 0.7f, 0.2f).recognize(byteArrayOf())

        assertEquals(listOf("Rawon", "Sate", "Soto"), predictions.map { it.label })
        assertEquals(0.7, predictions[1].confidence, 1e-6)
    }

    @Test
    fun logitsAreConvertedToProbabilities() = runTest {
        val predictions = recognizer(2.0f, 1.0f, 0.1f).recognize(byteArrayOf())

        assertEquals(1.0, predictions.sumOf { it.confidence }, 1e-6)
        assertTrue(predictions[0].confidence > predictions[1].confidence)
    }

    @Test
    fun scoreCountMismatchFails() = runTest {
        assertFailsWith<IllegalStateException> { recognizer(0.5f, 0.5f).recognize(byteArrayOf()) }
    }
}