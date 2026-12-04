package com.nafis.calories.data.sync

import io.ktor.http.HttpStatusCode

internal object SyncResponsePolicy {

    private val FINAL_REJECTIONS = setOf(
        HttpStatusCode.BadRequest,
        HttpStatusCode.Conflict,
        HttpStatusCode.Gone,
        HttpStatusCode.UnprocessableEntity
    )

    fun isFinalRejection(status: HttpStatusCode): Boolean = status in FINAL_REJECTIONS
}