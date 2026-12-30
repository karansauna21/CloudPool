package com.ksm.cloudpool

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ksm.cloudpool.core.designsystem.theme.CloudPoolTheme
import com.ksm.cloudpool.navigation.CloudPoolNavHost
import com.ksm.cloudpool.ui.MainViewModel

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

            CloudPoolTheme(
                themeMode = themePreferences.themeMode,
                useDynamicColor = themePreferences.useDynamicColor,
            ) {
                if (startupState.isReady) {
                    CloudPoolNavHost(
                        activity = this,
                        container = container,
                        viewModel = viewModel,
                        startOnHome = startupState.hasConnectedAccount,
                    )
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
