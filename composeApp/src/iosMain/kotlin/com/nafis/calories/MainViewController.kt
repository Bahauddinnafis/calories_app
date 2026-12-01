package com.nafis.calories

import androidx.compose.ui.window.ComposeUIViewController
import com.nafis.calories.core.config.AppConfig
import com.nafis.calories.data.offline.FoodImageClassifier
import com.nafis.calories.data.offline.FoodModelRunner
import com.nafis.calories.data.offline.IosFoodImageClassifier
import com.nafis.calories.di.initKoin
import org.koin.dsl.module
import platform.UIKit.UIViewController

/** Called once from the Swift app entry point before any UI is shown. */
fun configureApp(baseUrl: String, isDebug: Boolean, foodModelRunner: FoodModelRunner?) {
    initKoin(AppConfig.create(baseUrl, isDebug)) {
        foodModelRunner?.let { runner ->
            modules(module { single<FoodImageClassifier> { IosFoodImageClassifier(runner) } })
        }
    }
}

fun MainViewController(): UIViewController = ComposeUIViewController {
    CaloriesAppScreen()
}