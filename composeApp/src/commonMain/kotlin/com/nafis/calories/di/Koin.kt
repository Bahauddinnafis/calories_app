package com.nafis.calories.di

import androidx.room.RoomDatabase
import com.nafis.calories.core.config.AppConfig
import com.nafis.calories.core.network.HttpClientFactory
import com.nafis.calories.data.local.AppDatabase
import com.nafis.calories.data.local.buildAppDatabase
import com.nafis.calories.data.offline.BundledOfflineNutritionCatalog
import com.nafis.calories.data.offline.FoodImageClassifier
import com.nafis.calories.data.offline.TfliteOfflineFoodRecognizer
import com.nafis.calories.data.offline.UnavailableOfflineFoodRecognizer
import com.nafis.calories.data.remote.api.CaloriesApi
import com.nafis.calories.data.remote.session.SessionStore
import com.nafis.calories.data.repository.FoodAnalysisRepositoryImpl
import com.nafis.calories.data.repository.InsightRepositoryImpl
import com.nafis.calories.data.repository.MealRecommendationRepositoryImpl
import com.nafis.calories.data.repository.PackagedProductRepositoryImpl
import com.nafis.calories.data.repository.PendingScanRepositoryImpl
import com.nafis.calories.data.repository.ScanHistoryRepositoryImpl
import com.nafis.calories.data.repository.UserProfileRepositoryImpl
import com.nafis.calories.data.repository.WaterRepositoryImpl
import com.nafis.calories.data.repository.WorkoutRepositoryImpl
import com.nafis.calories.data.workout.ActiveWorkoutStore
import com.nafis.calories.data.workout.BundledWorkoutCatalog
import com.nafis.calories.data.workout.WorkoutSessionController
import com.nafis.calories.data.sync.CloudSyncManager
import com.nafis.calories.data.sync.OfflineReanalyzer
import com.nafis.calories.data.sync.PendingDeletionStore
import com.nafis.calories.data.sync.SyncTrigger
import com.nafis.calories.data.sync.WorkoutSyncEvents
import com.nafis.calories.data.sync.WorkoutSyncer
import com.nafis.calories.data.repository.WorkoutRecommendationRepositoryImpl
import com.nafis.calories.domain.repository.WorkoutRecommendationRepository
import com.nafis.calories.domain.repository.FoodAnalysisRepository
import com.nafis.calories.domain.repository.InsightRepository
import com.nafis.calories.domain.repository.MealRecommendationRepository
import com.nafis.calories.domain.repository.OfflineFoodRecognizer
import com.nafis.calories.domain.repository.OfflineNutritionCatalog
import com.nafis.calories.domain.repository.PackagedProductRepository
import com.nafis.calories.domain.repository.PendingScanRepository
import com.nafis.calories.domain.repository.ScanHistoryRepository
import com.nafis.calories.domain.repository.UserProfileRepository
import com.nafis.calories.domain.repository.WaterRepository
import com.nafis.calories.domain.repository.WorkoutCatalogRepository
import com.nafis.calories.domain.repository.WorkoutRepository
import com.nafis.calories.domain.repository.WorkoutTracker
import com.nafis.calories.domain.usecase.FinishWorkoutUseCase
import com.nafis.calories.domain.usecase.AnalyzeFoodUseCase
import com.nafis.calories.domain.usecase.GetScanDailyContextUseCase
import com.nafis.calories.domain.usecase.GetTodayWorkoutSummaryUseCase
import com.nafis.calories.domain.usecase.LogMealUseCase
import com.nafis.calories.ui.history.HistoryViewModel
import com.nafis.calories.ui.profile.ProfileViewModel
import com.nafis.calories.ui.scan.HomeViewModel
import com.nafis.calories.resources.Res
import com.nafis.calories.ui.scan.ScanViewModel
import com.nafis.calories.ui.workout.WorkoutViewModel
import com.nafis.calories.utils.ClockDayStartSource
import com.nafis.calories.utils.DayStartSource
import org.koin.core.module.dsl.factoryOf
import org.koin.core.context.startKoin
import org.koin.core.module.Module
import org.koin.core.module.dsl.bind
import org.koin.core.module.dsl.singleOf
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.KoinAppDeclaration
import org.koin.dsl.module
import kotlin.time.Clock

fun initKoin(config: AppConfig, appDeclaration: KoinAppDeclaration = {}) {
    val koin = startKoin {
        appDeclaration()
        modules(coreModule(config), platformModule, dataModule, syncModule, domainModule, viewModelModule)
    }.koin
    koin.get<CloudSyncManager>().start()
    koin.get<WorkoutTracker>()
}

private fun coreModule(config: AppConfig) = module {
    single { config }
    single<Clock> { Clock.System }
    single<DayStartSource> { ClockDayStartSource(get()) }
    singleOf(::SessionStore)
    single { HttpClientFactory.create(engine = get(), config = get(), sessionStore = get()) }
    singleOf(::CaloriesApi)
}

private val dataModule = module {
    single { get<RoomDatabase.Builder<AppDatabase>>().buildAppDatabase() }
    single { get<AppDatabase>().scanHistoryDao() }
    single { get<AppDatabase>().pendingScanDao() }
    single { get<AppDatabase>().workoutSessionDao() }

    singleOf(::ScanHistoryRepositoryImpl) { bind<ScanHistoryRepository>() }
    singleOf(::UserProfileRepositoryImpl) { bind<UserProfileRepository>() }
    singleOf(::WaterRepositoryImpl) { bind<WaterRepository>() }
    singleOf(::FoodAnalysisRepositoryImpl) { bind<FoodAnalysisRepository>() }
    singleOf(::PackagedProductRepositoryImpl) { bind<PackagedProductRepository>() }
    singleOf(::MealRecommendationRepositoryImpl) { bind<MealRecommendationRepository>() }
    singleOf(::InsightRepositoryImpl) { bind<InsightRepository>() }
    singleOf(::PendingScanRepositoryImpl) { bind<PendingScanRepository>() }
    singleOf(::WorkoutRepositoryImpl) { bind<WorkoutRepository>() }
    singleOf(::WorkoutRecommendationRepositoryImpl) { bind<WorkoutRecommendationRepository>() }
    single<WorkoutCatalogRepository> { BundledWorkoutCatalog { Res.readBytes(WORKOUT_CATALOG_PATH) } }
    singleOf(::ActiveWorkoutStore)
    single<WorkoutTracker> {
        WorkoutSessionController(
            sensors = get(),
            launcher = get(),
            store = get(),
            catalog = get(),
            profileRepository = get(),
            finishWorkout = get(),
            clock = get()
        )
    }

    single<OfflineNutritionCatalog> { BundledOfflineNutritionCatalog { Res.readBytes(OFFLINE_CATALOG_PATH) } }
    single<OfflineFoodRecognizer> {
        getOrNull<FoodImageClassifier>()?.let { classifier ->
            TfliteOfflineFoodRecognizer(
                classifier = classifier,
                modelUri = { Res.getUri(OFFLINE_MODEL_PATH) },
                readLabels = { Res.readBytes(OFFLINE_LABELS_PATH) }
            )
        } ?: UnavailableOfflineFoodRecognizer
    }
}

private val syncModule = module {
    singleOf(::SyncTrigger)
    singleOf(::PendingDeletionStore)
    singleOf(::OfflineReanalyzer)
    singleOf(::WorkoutSyncEvents)
    singleOf(::WorkoutSyncer)
    singleOf(::CloudSyncManager)
}

private val domainModule = module {
    factoryOf(::LogMealUseCase)
    factoryOf(::GetScanDailyContextUseCase)
    factoryOf(::AnalyzeFoodUseCase)
    factoryOf(::GetTodayWorkoutSummaryUseCase)
    factoryOf(::FinishWorkoutUseCase)
}

private val viewModelModule = module {
    viewModelOf(::ScanViewModel)
    viewModelOf(::HomeViewModel)
    viewModelOf(::HistoryViewModel)
    viewModelOf(::ProfileViewModel)
    viewModelOf(::WorkoutViewModel)
}

private const val OFFLINE_CATALOG_PATH = "files/offline_food_catalog.json"
private const val OFFLINE_MODEL_PATH = "files/food_model.tflite"
private const val OFFLINE_LABELS_PATH = "files/food_labels.json"
private const val WORKOUT_CATALOG_PATH = "files/workout_catalog.json"

internal expect val platformModule: Module