package com.nafis.calories.data.repository

import co.touchlab.kermit.Logger
import com.nafis.calories.data.remote.api.CaloriesApi
import com.nafis.calories.data.remote.dto.ApiErrorEnvelopeDto
import com.nafis.calories.data.remote.dto.RecalculateRequestDto
import com.nafis.calories.data.remote.dto.ScanResponseDto
import com.nafis.calories.data.remote.mapper.ScanMapper
import com.nafis.calories.domain.model.ScanCorrection
import com.nafis.calories.domain.model.ScanDailyContext
import com.nafis.calories.domain.model.ScanRequestException
import com.nafis.calories.domain.model.ScanResult
import com.nafis.calories.domain.repository.FoodAnalysisRepository
import io.ktor.client.call.body
import io.ktor.client.plugins.HttpRequestTimeoutException
import io.ktor.client.statement.HttpResponse
import io.ktor.http.HttpHeaders
import io.ktor.http.isSuccess
import kotlinx.io.IOException
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.TimeSource

class FoodAnalysisRepositoryImpl(private val api: CaloriesApi) : FoodAnalysisRepository {

    private val log = Logger.withTag("ScanBenchmark")

    override suspend fun scan(jpegImage: ByteArray, dailyContext: ScanDailyContext?): Result<ScanResult> {
        if (jpegImage.size > MAX_IMAGE_SIZE_BYTES) {
            return Result.failure(Exception("Ukuran gambar terlalu besar. Maksimum 5MB."))
        }
        val startTime = TimeSource.Monotonic.markNow()
        log.i { "[NETWORK_SCAN] Starting upload of ${jpegImage.size / 1024} KB (${jpegImage.size} bytes) to api/v1/scans..." }
        val result = request { api.scanFood(jpegImage, dailyContext) }
        val duration = startTime.elapsedNow().inWholeMilliseconds
        log.i { "[NETWORK_SCAN] Completed in ${duration}ms | Success: ${result.isSuccess}" }
        return result
    }

    override suspend fun recalculate(scanId: String, correction: ScanCorrection): Result<ScanResult> =
        request { api.recalculate(scanId, RecalculateRequestDto.from(correction)) }
            .map { it.copy(isUserCorrected = true) }

    override suspend fun estimate(correction: ScanCorrection): Result<ScanResult> =
        request { api.estimateNutrition(RecalculateRequestDto.from(correction)) }

    private suspend fun request(call: suspend () -> HttpResponse): Result<ScanResult> =
        try {
            val response = call()
            val serverTiming = response.headers["Server-Timing"]
            if (!serverTiming.isNullOrBlank()) {
                log.i { "[SERVER_TIMING] $serverTiming" }
            }
            if (response.status.isSuccess()) {
                Result.success(ScanMapper.toDomain(response.body<ScanResponseDto>()))
            } else {
                Result.failure(errorFrom(response))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            log.w(e) { "[NETWORK_EXCEPTION] ${e.message}" }
            Result.failure(exceptionFor(e))
        }

    private suspend fun errorFrom(response: HttpResponse): ScanRequestException {
        val status = response.status.value
        val error = runCatching { response.body<ApiErrorEnvelopeDto>().error }.getOrNull()
        val retryAfterSeconds = parseRetryAfter(response.headers[HttpHeaders.RetryAfter])
        log.w { "[NETWORK_ERROR] HTTP Status: $status | Code: ${error?.code} | Retry-After: $retryAfterSeconds" }
        val message = if (error?.code == CODE_AI_RATE_LIMITED) {
            rateLimitedMessage(retryAfterSeconds)
        } else {
            error?.message?.takeIf { it.isNotBlank() } ?: messageForStatus(status)
        }
        return ScanRequestException(
            message = message,
            code = error?.code,
            retryable = error?.retryable ?: true,
            retryAfterSeconds = retryAfterSeconds
        )
    }

    private fun parseRetryAfter(header: String?): Int? =
        header?.trim()?.toIntOrNull()?.takeIf { it > 0 }?.coerceAtMost(MAX_RETRY_AFTER_SECONDS)

    private fun rateLimitedMessage(retryAfterSeconds: Int?): String =
        if (retryAfterSeconds != null) {
            "Layanan analisis sedang sibuk. Coba lagi dalam $retryAfterSeconds detik."
        } else {
            "Layanan analisis sedang sibuk. Tunggu sebentar, lalu coba lagi."
        }

    private fun messageForStatus(code: Int): String = when (code) {
        400 -> "Foto tidak dapat dibaca. Coba gunakan foto makanan yang lebih jelas."
        401 -> "Sesi Anda tidak valid. Silakan coba lagi."
        413 -> "Ukuran foto terlalu besar. Gunakan foto di bawah 5 MB."
        422 -> "Data belum lengkap. Pastikan nama makanan, nama bahan, dan beratnya sudah diisi dengan benar."
        429 -> "Terlalu banyak permintaan dalam waktu singkat. Tunggu sebentar, lalu coba lagi."
        in 500..599 -> "Layanan sedang mengalami gangguan. Silakan coba lagi dalam beberapa saat."
        else -> "Terjadi kendala saat menghubungi layanan (kode $code). Silakan coba lagi."
    }

    private fun exceptionFor(e: Exception): ScanRequestException = when (e) {
        is HttpRequestTimeoutException -> ScanRequestException("Analisis memakan waktu terlalu lama. Silakan coba lagi.")
        is IOException -> ScanRequestException(
            message = "Tidak dapat terhubung. Periksa koneksi internet Anda, lalu coba lagi.",
            code = ScanRequestException.CODE_NETWORK_UNAVAILABLE
        )
        else -> ScanRequestException("Terjadi kendala saat menganalisis foto. Silakan coba lagi.")
    }

    private companion object {
        const val MAX_IMAGE_SIZE_BYTES = 5 * 1024 * 1024
        const val MAX_RETRY_AFTER_SECONDS = 300
        const val CODE_AI_RATE_LIMITED = "ai_rate_limited"
    }
}