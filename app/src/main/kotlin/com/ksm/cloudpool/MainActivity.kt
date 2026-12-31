package com.ksm.cloudpool

import android.content.Context
import android.content.res.Configuration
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
import androidx.compose.ui.platform.LocalContext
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

            // In-place locale override: switching English / Punjabi / Hindi updates
            // every stringResource() immediately with ZERO Activity recreation or blink.
            val baseContext = LocalContext.current
            val baseConfig = LocalConfiguration.current
            val localizedContextAndConfig = remember(themePreferences.languageTag, baseConfig) {
                buildLocalizedContext(baseContext, baseConfig, themePreferences.languageTag)
            }

            CompositionLocalProvider(
                LocalContext provides localizedContextAndConfig.first,
                LocalConfiguration provides localizedContextAndConfig.second,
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
        viewModel.onAppBackgrounded()
    }
}

private fun buildLocalizedContext(
    baseContext: Context,
    baseConfig: Configuration,
    languageTag: String,
): Pair<Context, Configuration> {
    if (languageTag.isBlank()) return baseContext to baseConfig
    val locale = Locale.forLanguageTag(languageTag)
    Locale.setDefault(locale)
    val newConfig = Configuration(baseConfig).apply {
        setLocale(locale)
        setLayoutDirection(locale)
    }
    val wrapped = baseContext.createConfigurationContext(newConfig)
    return wrapped to newConfig
}
