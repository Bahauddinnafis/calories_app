package com.nafis.calories.data.offline

import android.content.res.AssetManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.google.ai.edge.litert.Accelerator
import com.google.ai.edge.litert.CompiledModel
import com.google.ai.edge.litert.Environment

class LiteRtFoodImageClassifier(private val assets: AssetManager) : FoodImageClassifier {

    private val environment by lazy { Environment.create() }

    override fun classify(modelUri: String, jpegImage: ByteArray): FloatArray {
        val input = preprocess(jpegImage)
        val model = CompiledModel.create(
            assets,
            modelUri.removePrefix(ANDROID_ASSET_URI_PREFIX),
            CompiledModel.Options(Accelerator.CPU),
            environment
        )
        try {
            val inputs = model.createInputBuffers()
            val outputs = model.createOutputBuffers()
            try {
                inputs[0].writeFloat(input)
                model.run(inputs, outputs)
                return outputs[0].readFloat()
            } finally {
                (inputs + outputs).forEach { it.close() }
            }
        } finally {
            model.close()
        }
    }

    private fun preprocess(jpegImage: ByteArray): FloatArray {
        val decoded = BitmapFactory.decodeByteArray(
            jpegImage,
            0,
            jpegImage.size,
            BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.ARGB_8888 }
        ) ?: error("Image could not be decoded")
        val scaled = Bitmap.createScaledBitmap(decoded, INPUT_SIZE, INPUT_SIZE, true)
        val pixels = IntArray(INPUT_SIZE * INPUT_SIZE)
        scaled.getPixels(pixels, 0, INPUT_SIZE, 0, 0, INPUT_SIZE, INPUT_SIZE)
        if (scaled !== decoded) scaled.recycle()
        decoded.recycle()

        val input = FloatArray(pixels.size * CHANNELS)
        pixels.forEachIndexed { index, pixel ->
            input[index * CHANNELS] = (pixel shr 16 and 0xFF).toFloat()
            input[index * CHANNELS + 1] = (pixel shr 8 and 0xFF).toFloat()
            input[index * CHANNELS + 2] = (pixel and 0xFF).toFloat()
        }
        return input
    }

    private companion object {
        const val ANDROID_ASSET_URI_PREFIX = "file:///android_asset/"
        const val INPUT_SIZE = 224
        const val CHANNELS = 3
    }
}