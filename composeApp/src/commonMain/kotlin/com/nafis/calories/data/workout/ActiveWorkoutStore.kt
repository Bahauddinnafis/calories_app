package com.nafis.calories.data.workout

import co.touchlab.kermit.Logger
import com.nafis.calories.core.serialization.AppJson
import com.nafis.calories.core.storage.KeyValueStoreFactory

class ActiveWorkoutStore(storeFactory: KeyValueStoreFactory) {

    private val store = storeFactory.create(PREFS_NAME)

    fun load(): WorkoutSessionState? {
        val raw = store.getString(KEY_SESSION) ?: return null
        return runCatching { AppJson.decodeFromString<WorkoutSessionState>(raw) }
            .onFailure { Logger.withTag("ActiveWorkout").w(it) { "Stored workout session is unreadable" } }
            .getOrNull()
    }

    fun save(state: WorkoutSessionState) {
        store.edit { putString(KEY_SESSION, AppJson.encodeToString(state)) }
    }

    fun clear() {
        store.edit { remove(KEY_SESSION) }
    }

    private companion object {
        const val PREFS_NAME = "active_workout"
        const val KEY_SESSION = "session"
    }
}