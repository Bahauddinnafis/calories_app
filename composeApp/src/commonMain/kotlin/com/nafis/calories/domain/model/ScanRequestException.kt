package com.nafis.calories.domain.model

class ScanRequestException(
    message: String,
    val code: String? = null,
    val retryable: Boolean = true,
    val retryAfterSeconds: Int? = null
) : Exception(message) {

    companion object {
        const val CODE_NETWORK_UNAVAILABLE = "network_unavailable"
    }
}

val Throwable.isNetworkUnavailable: Boolean
    get() = (this as? ScanRequestException)?.code == ScanRequestException.CODE_NETWORK_UNAVAILABLE