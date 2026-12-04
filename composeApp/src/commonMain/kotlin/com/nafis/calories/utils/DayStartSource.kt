package com.nafis.calories.utils

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlin.time.Clock

fun interface DayStartSource {
    fun startOfToday(): Flow<Long>
}

class ClockDayStartSource(private val clock: Clock) : DayStartSource {

    override fun startOfToday(): Flow<Long> = flow {
        while (true) {
            val now = clock.now().toEpochMilliseconds()
            emit(DailyTotals.startOfDay(now))
            delay((DailyTotals.startOfNextDay(now) - now).coerceAtLeast(0) + DAY_CHANGE_MARGIN_MS)
        }
    }.distinctUntilChanged()

    private companion object {
        const val DAY_CHANGE_MARGIN_MS = 1_000L
    }
}