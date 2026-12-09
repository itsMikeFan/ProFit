package io.github.itsmikefan.profit

import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import io.github.itsmikefan.profit.reminders.Reminders
import io.github.itsmikefan.profit.ui.ProFitApp
import io.github.itsmikefan.profit.ui.theme.ProFitTheme
import io.github.itsmikefan.profit.ui.theme.ThemeStore

class HomeActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val theme = ThemeStore.state(this)
        setContent {
            val themeId by theme
            ProFitTheme(themeId) {
                val bg = MaterialTheme.colorScheme.background
                val light = bg.luminance() > 0.5f
                val background = bg.toArgb()
                LaunchedEffect(light, background) {
                    // Window colour shows before Compose draws (launch, rotation); bar icons must contrast the theme.
                    window.setBackgroundDrawable(ColorDrawable(background))
                    val style = if (light) SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT) else SystemBarStyle.dark(Color.TRANSPARENT)
                    enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
                }
                ProFitApp(open = intent.getStringExtra(Reminders.EXTRA_OPEN))
            }
        }
    }
}
