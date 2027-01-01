package com.ksm.cloudpool

import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalResources
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ksm.cloudpool.core.designsystem.theme.CloudPoolTheme
import com.ksm.cloudpool.navigation.CloudPoolNavHost
import com.ksm.cloudpool.ui.MainViewModel
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private val viewModel: MainViewModel by viewModels {
        val container = (application as CloudPoolApp).container
        MainViewModel.Factory(container)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        val splashScreen = installSplashScreen()
        super.onCreate(savedInstanceState)

        splashScreen.setKeepOnScreenCondition {
            !viewModel.startupState.value.isReady
        }

        enableEdgeToEdge()

        val container = (application as CloudPoolApp).container

        setContent {
            val startupState by viewModel.startupState.collectAsStateWithLifecycle()
            val themePreferences by viewModel.themePreferences.collectAsStateWithLifecycle()
            val secureScreenActive by viewModel.secureScreenActive.collectAsStateWithLifecycle()

            LaunchedEffect(secureScreenActive) {
                if (secureScreenActive) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                }
            }

            // Update default Locale safely as a side-effect (never during pure composition).
            LaunchedEffect(themePreferences.languageTag) {
                val tag = themePreferences.languageTag
                runCatching {
                    val target = if (tag.isBlank()) {
                        Resources.getSystem().configuration.locales.get(0) ?: Locale.getDefault()
                    } else {
                        Locale.forLanguageTag(tag)
                    }
                    Locale.setDefault(target)
                }
            }

            // Keep LocalContext as the REAL MainActivity (prevents ClassCastException /
            // AndroidRuntimeException crashes inside Compose, Navigation, Dialogs & Biometrics).
            // Override ONLY LocalResources + LocalConfiguration so every stringResource()
            // switches instantaneously in-place with ZERO Activity recreation or blink.
            val baseConfig = LocalConfiguration.current
            val baseResources = LocalResources.current
            val (localizedConfig, localizedResources) = remember(
                themePreferences.languageTag,
                baseConfig,
                baseResources,
            ) {
                buildLocalizedResources(
                    activityContext = this@MainActivity,
                    baseConfig = baseConfig,
                    baseResources = baseResources,
                    languageTag = themePreferences.languageTag,
                )
            }

            CompositionLocalProvider(
                LocalConfiguration provides localizedConfig,
                LocalResources provides localizedResources,
            ) {
                CloudPoolTheme(
                    themeMode = themePreferences.themeMode,
                    useDynamicColor = themePreferences.useDynamicColor,
                    colorPalette = themePreferences.colorPalette,
                ) {
                    if (startupState.isReady) {
                        CloudPoolNavHost(
                            activity = this@MainActivity,
                            container = container,
                            viewModel = viewModel,
                            startOnHome = startupState.hasConnectedAccount,
                        )
                    }
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        viewModel.onAppForegrounded()
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) {
            viewModel.onAppBackgrounded()
        }
    }
}

private fun buildLocalizedResources(
    activityContext: Context,
    baseConfig: Configuration,
    baseResources: Resources,
    languageTag: String,
): Pair<Configuration, Resources> {
    if (languageTag.isBlank()) return baseConfig to baseResources
    return runCatching {
        val locale = Locale.forLanguageTag(languageTag)
        val newConfig = Configuration(baseConfig).apply {
            setLocale(locale)
            setLayoutDirection(locale)
        }
        val localizedRes = activityContext.createConfigurationContext(newConfig).resources
        newConfig to localizedRes
    }.getOrElse {
        baseConfig to baseResources
    }
}
