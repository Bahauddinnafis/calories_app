package com.nafis.calories

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import com.nafis.calories.ui.history.HistoryScreen
import com.nafis.calories.ui.history.HistoryViewModel
import com.nafis.calories.ui.navigation.AppTab
import com.nafis.calories.ui.navigation.CaloriesBottomBar
import com.nafis.calories.ui.onboarding.OnboardingScreen
import com.nafis.calories.ui.platform.CameraPermissionState
import com.nafis.calories.ui.platform.rememberCameraPermissionState
import com.nafis.calories.ui.profile.ProfileScreen
import com.nafis.calories.ui.profile.ProfileViewModel
import com.nafis.calories.ui.profile.TargetScreen
import com.nafis.calories.ui.scan.HomeScreen
import com.nafis.calories.ui.scan.HomeViewModel
import com.nafis.calories.ui.scan.ScanFlow
import com.nafis.calories.ui.scan.ScanUiState
import com.nafis.calories.ui.scan.ScanViewModel
import com.nafis.calories.ui.theme.CaloriesTheme
import com.nafis.calories.ui.workout.ActiveWorkoutBanner
import com.nafis.calories.ui.workout.WorkoutScreen
import com.nafis.calories.ui.workout.WorkoutScreenState
import com.nafis.calories.ui.workout.WorkoutViewModel
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun CaloriesAppScreen() {
    CaloriesTheme {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            val profileViewModel = koinViewModel<ProfileViewModel>()
            val savedProfile by profileViewModel.profile.collectAsStateWithLifecycle()
            val cameraPermission = rememberCameraPermissionState()
            var forceOnboarding by rememberSaveable { mutableStateOf(false) }

            when {
                forceOnboarding || savedProfile?.isOnboardingCompleted != true -> OnboardingScreen(
                    initialProfile = savedProfile,
                    onComplete = { newProfile ->
                        profileViewModel.saveProfile(newProfile)
                        forceOnboarding = false
                    }
                )
                else -> MainApp(
                    profileViewModel = profileViewModel,
                    cameraPermission = cameraPermission,
                    onStartOnboarding = { forceOnboarding = true }
                )
            }
        }
    }
}

@Composable
private fun MainApp(
    profileViewModel: ProfileViewModel,
    cameraPermission: CameraPermissionState,
    onStartOnboarding: () -> Unit
) {
    val scanViewModel = koinViewModel<ScanViewModel>()
    val homeViewModel = koinViewModel<HomeViewModel>()
    val historyViewModel = koinViewModel<HistoryViewModel>()
    val workoutViewModel = koinViewModel<WorkoutViewModel>()

    var selectedTab by rememberSaveable { mutableStateOf(AppTab.Home) }
    var isProfileOpen by rememberSaveable { mutableStateOf(false) }
    val scanState by scanViewModel.uiState.collectAsStateWithLifecycle()
    val dailyTargets by profileViewModel.dailyTargets.collectAsStateWithLifecycle()
    val workoutState by workoutViewModel.uiState.collectAsStateWithLifecycle()
    val isWorkoutDetailOpen = selectedTab == AppTab.Workout && workoutState.screen != WorkoutScreenState.Overview

    LifecycleResumeEffect(homeViewModel, workoutViewModel) {
        homeViewModel.refreshWater()
        workoutViewModel.onAppForeground()
        onPauseOrDispose { }
    }

    NavigationBackHandler(
        state = rememberNavigationEventState(currentInfo = NavigationEventInfo.None),
        isBackEnabled = isProfileOpen || selectedTab != AppTab.Home || scanState !is ScanUiState.Home,
        onBackCompleted = {
            when {
                isProfileOpen -> isProfileOpen = false
                scanState is ScanUiState.Editing -> scanViewModel.cancelCorrection()
                scanState !is ScanUiState.Home -> scanViewModel.resetState()
                isWorkoutDetailOpen -> workoutViewModel.back()
                else -> selectedTab = AppTab.Home
            }
        }
    )

    val showBottomBar = !isProfileOpen && !isWorkoutDetailOpen &&
        (scanState is ScanUiState.Home || scanState is ScanUiState.Success || scanState is ScanUiState.Warning)
    val openWorkout = {
        isProfileOpen = false
        selectedTab = AppTab.Workout
    }

    Scaffold(
        bottomBar = {
            if (showBottomBar) {
                Column {
                    workoutState.activeWorkout?.let { workout ->
                        ActiveWorkoutBanner(
                            workout = workout,
                            onClick = {
                                if (scanState !is ScanUiState.Home) scanViewModel.resetState()
                                openWorkout()
                                workoutViewModel.openLive()
                            }
                        )
                    }
                    CaloriesBottomBar(
                        selectedTab = selectedTab,
                        onTabSelected = { tab ->
                            selectedTab = tab
                            isProfileOpen = false
                            if (scanState !is ScanUiState.Home) scanViewModel.resetState()
                        },
                        onScanClick = scanViewModel::openScanner
                    )
                }
            }
        }
    ) { paddingValues ->
        if (isProfileOpen) {
            ProfileScreen(
                viewModel = profileViewModel,
                onEditProfiling = onStartOnboarding,
                onBack = { isProfileOpen = false }
            )
        } else if (scanState !is ScanUiState.Home) {
            ScanFlow(
                state = scanState,
                viewModel = scanViewModel,
                cameraPermission = cameraPermission,
                contentPadding = paddingValues
            )
        } else Box(modifier = Modifier.padding(paddingValues)) {
            when (selectedTab) {
                AppTab.Home -> HomeScreen(
                    viewModel = homeViewModel,
                    onEntryClick = scanViewModel::showHistoryDetail,
                    onReviewPendingScan = scanViewModel::reviewPendingScan,
                    onOpenProfile = { isProfileOpen = true },
                    onOpenHistory = { selectedTab = AppTab.History },
                    workoutSummary = workoutState.today,
                    activeWorkout = workoutState.activeWorkout,
                    onOpenWorkout = openWorkout
                )
                AppTab.History -> HistoryScreen(
                    viewModel = historyViewModel,
                    onHistoryItemClick = { entry, image ->
                        scanViewModel.showHistoryDetail(entry, image)
                        selectedTab = AppTab.Home
                    },
                    dailyTargetKcal = dailyTargets.energyKcal
                )
                AppTab.Target -> TargetScreen(viewModel = profileViewModel, onEditProfiling = onStartOnboarding)
                AppTab.Workout -> WorkoutScreen(viewModel = workoutViewModel)
            }
        }
    }
}