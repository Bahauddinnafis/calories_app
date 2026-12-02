package com.nafis.calories.ui.platform

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.isGranted
import com.google.accompanist.permissions.rememberMultiplePermissionsState
import com.google.accompanist.permissions.shouldShowRationale

@OptIn(ExperimentalPermissionsApi::class)
@Composable
actual fun rememberWorkoutPermissionState(needsGps: Boolean): WorkoutPermissionState {
    val context = LocalContext.current
    val permissions = buildList {
        add(Manifest.permission.ACTIVITY_RECOGNITION)
        add(Manifest.permission.POST_NOTIFICATIONS)
        if (needsGps) {
            add(Manifest.permission.ACCESS_FINE_LOCATION)
            add(Manifest.permission.ACCESS_COARSE_LOCATION)
        }
    }
    val state = rememberMultiplePermissionsState(permissions)
    var hasRequested by rememberSaveable { mutableStateOf(false) }

    fun granted(permission: String) =
        state.permissions.firstOrNull { it.permission == permission }?.status?.isGranted == true

    val missing = state.permissions.filterNot { it.status.isGranted }
    val permanentlyDenied = hasRequested && missing.isNotEmpty() && missing.none { it.status.shouldShowRationale }

    return object : WorkoutPermissionState {
        override val canCountSteps = granted(Manifest.permission.ACTIVITY_RECOGNITION)
        override val canUseGps = granted(Manifest.permission.ACCESS_FINE_LOCATION)
        override val canNotify = granted(Manifest.permission.POST_NOTIFICATIONS)
        override val isPermanentlyDenied = permanentlyDenied

        override fun request() {
            if (permanentlyDenied) {
                val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(intent)
            } else {
                hasRequested = true
                state.launchMultiplePermissionRequest()
            }
        }
    }
}