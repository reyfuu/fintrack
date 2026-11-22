package com.fintrack.app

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
import com.fintrack.app.data.ThemeMode
import com.fintrack.app.ui.FintrackScreen
import com.fintrack.app.ui.FintrackViewModel
import com.fintrack.app.ui.theme.FintrackTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val container = (application as FintrackApp).container

        setContent {
            val themeMode by container.themePreferences.themeMode.collectAsStateWithLifecycle()
            val systemDark = isSystemInDarkTheme()
            val isDark = when (themeMode) {
                ThemeMode.SYSTEM -> systemDark
                ThemeMode.DARK -> true
                ThemeMode.LIGHT -> false
            }

            LaunchedEffect(isDark) {
                val style = if (isDark) {
                    SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(
                        android.graphics.Color.TRANSPARENT,
                        android.graphics.Color.TRANSPARENT
                    )
                }
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            }

            FintrackTheme(darkTheme = isDark) {
                val vm: FintrackViewModel = viewModel(
                    factory = FintrackViewModel.factory(container.transactionRepository)
                )
                FintrackScreen(
                    viewModel = vm,
                    isDarkTheme = isDark,
                    onToggleTheme = {
                        container.themePreferences.setThemeMode(
                            if (isDark) ThemeMode.LIGHT else ThemeMode.DARK
                        )
                    }
                )
            }
        }
    }
}
