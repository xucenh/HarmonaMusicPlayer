package com.xucenh.harmona

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.xucenh.harmona.ui.HarmonaApp
import com.xucenh.harmona.ui.HarmonaViewModel
import com.xucenh.harmona.ui.theme.HarmonaTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val settingsRepository = (application as HarmonaApplication).settingsRepository
        setContent {
            val viewModel: HarmonaViewModel = viewModel()
            val settings by settingsRepository.settings.collectAsStateWithLifecycle()
            val darkTheme = settings.themeMode.isDark(isSystemInDarkTheme())
            LaunchedEffect(darkTheme) {
                enableEdgeToEdge(
                    statusBarStyle = SystemBarStyle.auto(
                        Color.TRANSPARENT,
                        Color.TRANSPARENT,
                    ) { darkTheme },
                    navigationBarStyle = SystemBarStyle.auto(
                        NavLightScrim,
                        NavDarkScrim,
                    ) { darkTheme },
                )
            }
            HarmonaTheme(darkTheme = darkTheme, dynamicColor = settings.dynamicColor) {
                HarmonaApp(
                    viewModel = viewModel,
                    settings = settings,
                    onSettingsChange = settingsRepository::set,
                    onResetSettings = {
                        settingsRepository.reset()
                        viewModel.resetLibrarySorts()
                    },
                )
            }
        }
    }

    private companion object {
        const val NavLightScrim = 0xE6FFFFFF.toInt()
        const val NavDarkScrim = 0x801B1B1B.toInt()
    }
}
