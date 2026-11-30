package com.nafis.calories.domain.model

class ScanRequestException(
    message: String,
    val code: String? = null,
    val retryable: Boolean = true,
    val retryAfterSeconds: Int? = null
) : Exception(message)