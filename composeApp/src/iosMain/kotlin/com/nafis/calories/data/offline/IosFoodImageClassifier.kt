package com.nafis.calories.data.offline

import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import platform.Foundation.NSData
import platform.Foundation.NSURL
import platform.Foundation.create

interface FoodModelRunner {
    fun run(modelPath: String, jpegImage: NSData): List<Float>?
}

class IosFoodImageClassifier(private val runner: FoodModelRunner) : FoodImageClassifier {

    override fun classify(modelUri: String, jpegImage: ByteArray): FloatArray {
        val modelPath = NSURL.URLWithString(modelUri)?.path ?: error("Invalid model uri: $modelUri")
        val scores = runner.run(modelPath, jpegImage.toNSData()) ?: error("Food model inference failed")
        return scores.toFloatArray()
    }

    @OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)
    private fun ByteArray.toNSData(): NSData = usePinned { pinned ->
        NSData.create(bytes = pinned.addressOf(0), length = size.toULong())
    }
}