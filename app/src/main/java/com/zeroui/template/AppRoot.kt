package com.zeroui.template

import com.slimenull.customsidebuttonfunctions.R
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.zeroui.kit.components.ZeroPageFrame
import com.zeroui.kit.motion.ZeroMotion
import com.zeroui.kit.navigation.PageTransition
import com.zeroui.kit.navigation.ZeroNavHost
import com.zeroui.kit.navigation.page
import com.zeroui.kit.navigation.pushUnique
import com.zeroui.template.feature.main.MainScreen
import com.zeroui.template.feature.settings.AboutPage
import com.zeroui.template.feature.settings.AppSettingsPage
import com.zeroui.template.feature.settings.ContributorsPage
import com.zeroui.template.feature.settings.GlassIntensityPage
import com.zeroui.template.feature.settings.HomeBackgroundPage
import com.zeroui.template.feature.settings.LicensesPage
import com.zeroui.template.feature.settings.NavTabsPage
import com.zeroui.template.feature.settings.ThemeSettingsPage
import com.zeroui.template.navigation.AppRoute
import top.yukonga.miuix.kmp.basic.SnackbarHost
import top.yukonga.miuix.kmp.basic.SnackbarHostState
import top.yukonga.miuix.kmp.nav.core.NavController
import top.yukonga.miuix.kmp.nav.core.rememberNavController
import kotlinx.coroutines.launch

/** Chooses between the welcome flow and the main navigation graph. */
@Composable
fun AppRoot(welcomeCompleted: Boolean, pageTransition: PageTransition) {
    AppNavGraph(pageTransition)
}

@Composable
private fun AppNavGraph(pageTransition: PageTransition) {
    val controller = rememberNavController<AppRoute>(AppRoute.Main)
    ZeroNavHost(
        controller = controller,
        transition = pageTransition,
    ) {
        page<AppRoute.Main>(controller) {
            MainScreen(
                // Main stays composed under pushed pages; this tells it when it is covered.
                isActive = controller.backStack.size == 1,
                onNavigate = { route -> controller.pushUnique(route) },
            )
        }
        page<AppRoute.KeyLabDetail>(controller) { route ->
            com.slimenull.customsidebuttonfunctions.ZeroKeyDetail(route.screen,
                openDetail = { controller.pushUnique(AppRoute.KeyLabDetail(it)) },
                onBack = { controller.pop() })
        }
        page<AppRoute.AppSettings>(controller) {
            SettingsPage(controller, R.string.zero_app_settings) { padding ->
                AppSettingsPage(
                    pad = padding,
                    onTheme = { controller.pushUnique(AppRoute.Theme) },
                    onAbout = { controller.pushUnique(AppRoute.About) },
                )
            }
        }
        page<AppRoute.Theme>(controller) {
            SettingsPage(controller, R.string.zero_theme_settings) { padding ->
                ThemeSettingsPage(
                    pad = padding,
                    onGlassIntensity = { controller.pushUnique(AppRoute.GlassIntensity) },
                    onNavTabs = { controller.pushUnique(AppRoute.NavTabs) },
                    onHomeBackground = { controller.pushUnique(AppRoute.HomeBackground) },
                )
            }
        }
        page<AppRoute.NavTabs>(controller) {
            SettingsPage(controller, R.string.zero_nav_tabs_title) { padding -> NavTabsPage(padding) }
        }
        page<AppRoute.HomeBackground>(controller) {
            val snackbar = remember { SnackbarHostState() }
            val scope = rememberCoroutineScope()
            SettingsPage(controller, R.string.zero_home_bg_title, snackbar) { padding ->
                HomeBackgroundPage(
                    pad = padding,
                    toast = { message -> scope.launch { snackbar.showSnackbar(message) } },
                )
            }
        }
        page<AppRoute.GlassIntensity>(controller) {
            SettingsPage(controller, R.string.zero_glass_intensity) { padding -> GlassIntensityPage(padding) }
        }
        page<AppRoute.About>(controller) {
            SettingsPage(controller, R.string.zero_about) { padding ->
                AboutPage(
                    pad = padding,
                    onLicenses = { controller.pushUnique(AppRoute.Licenses) },
                    onContributors = { controller.pushUnique(AppRoute.Contributors) },
                )
            }
        }
        page<AppRoute.Licenses>(controller) {
            SettingsPage(controller, R.string.zero_open_source_licenses) { padding -> LicensesPage(padding) }
        }
        page<AppRoute.Contributors>(controller) {
            SettingsPage(controller, R.string.zero_contributors_title) { padding -> ContributorsPage(padding) }
        }

    }
}

@Composable
private fun SettingsPage(
    controller: NavController,
    titleRes: Int,
    snackbar: SnackbarHostState? = null,
    content: @Composable (PaddingValues) -> Unit,
) {
    ZeroPageFrame(
        title = stringResource(titleRes),
        onBack = { controller.pop() },
        bottomInset = 96.dp,
        snackbarHost = { if (snackbar != null) SnackbarHost(snackbar) },
        content = content,
    )
}
