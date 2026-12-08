package com.dermascan.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import com.dermascan.app.ml.DermaScanEngine
import com.dermascan.app.ui.DermaScanScreen

private val DermaColorScheme = lightColorScheme(
    primary = Color(0xFF0F766E),
    onPrimary = Color.White,
    secondary = Color(0xFF0369A1),
    background = Color(0xFFF8FAFC),
    surface = Color.White,
    surfaceVariant = Color(0xFFF1F5F9),
)

class MainActivity : ComponentActivity() {
    private lateinit var engine: DermaScanEngine

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        engine = DermaScanEngine(applicationContext)

        setContent {
            MaterialTheme(colorScheme = DermaColorScheme) {
                DermaScanScreen(engine = engine)
            }
        }
    }

    override fun onDestroy() {
        engine.close()
        super.onDestroy()
    }
}
