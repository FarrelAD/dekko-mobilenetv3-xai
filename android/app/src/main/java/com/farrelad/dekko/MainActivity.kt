package com.farrelad.dekko

import android.content.res.Configuration
import android.graphics.Color
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import com.farrelad.dekko.ui.DermaScanApp
import com.farrelad.dekko.ui.theme.DermaScanTheme

class MainActivity : AppCompatActivity() {
    private val activeConfigState = mutableStateOf<Configuration?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        activeConfigState.value = Configuration(resources.configuration)
        enableEdgeToEdge(
            statusBarStyle =
                SystemBarStyle.light(
                    Color.TRANSPARENT,
                    Color.TRANSPARENT,
                ),
            navigationBarStyle =
                SystemBarStyle.light(
                    Color.TRANSPARENT,
                    Color.TRANSPARENT,
                ),
        )

        setContent {
            val baseContext = LocalContext.current
            val config = activeConfigState.value ?: LocalConfiguration.current
            val localizedContext =
                remember(baseContext, config) {
                    baseContext.createConfigurationContext(config)
                }
            CompositionLocalProvider(
                LocalConfiguration provides config,
                LocalContext provides localizedContext,
            ) {
                DermaScanTheme {
                    DermaScanApp()
                }
            }
        }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        activeConfigState.value = Configuration(newConfig)
    }
}
