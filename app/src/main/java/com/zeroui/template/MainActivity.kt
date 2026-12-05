package com.zeroui.template

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zeroui.kit.components.HighRefreshRateEffect
import com.zeroui.kit.components.LocalRefreshRatePreference
import com.zeroui.kit.theme.ZeroTheme
import com.zeroui.template.data.HomeBackground
import com.zeroui.template.data.LocaleHelper
import com.zeroui.template.data.toThemeSettings
import com.zeroui.template.feature.settings.AppController
import com.zeroui.template.feature.settings.LocalAppController
import com.zeroui.template.feature.settings.LocalAppearanceExtras
import com.zeroui.template.feature.settings.LocalMonetEnabled
import com.zeroui.template.feature.settings.languageOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Hosts the original ZeroUI appearance controller and application navigation. */
@androidx.compose.runtime.Composable
fun ZeroUIHost(activity: androidx.activity.ComponentActivity) {
    val repository = (activity.application as ZeroApp).container.settings
    val settingsState = repository.settings.collectAsStateWithLifecycle()
    val settings = settingsState.value
    val backgroundSeed = remember { mutableIntStateOf(0) }
    LaunchedEffect(settings.homeBackground) {
        backgroundSeed.intValue = withContext(Dispatchers.IO) {
            HomeBackground.cachedSeed(activity, settings.homeBackground)
        }
    }
    HighRefreshRateEffect(settings.extras.refreshRate)
    val controller = remember(repository) {
        AppController(settingsState = settingsState, backgroundSeedState = backgroundSeed,
            update = repository::update, reset = repository::resetAppearance)
    }
    ZeroTheme(settings.toThemeSettings(backgroundSeed.intValue)) {
        CompositionLocalProvider(
            LocalAppController provides controller,
            LocalAppearanceExtras provides settings.extras,
            LocalMonetEnabled provides settings.monet,
            LocalRefreshRatePreference provides settings.extras.refreshRate,
        ) {
            AppRoot(welcomeCompleted = settings.welcomeCompleted, pageTransition = settings.extras.pageTransition)
        }
    }
}
