package com.nafis.calories.data.sync

import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

class WorkoutSyncEvents {

    private val changes = MutableSharedFlow<Unit>(extraBufferCapacity = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)

    val serverHistoryChanged: SharedFlow<Unit> = changes.asSharedFlow()

    fun notifyServerHistoryChanged() {
        changes.tryEmit(Unit)
    }
}