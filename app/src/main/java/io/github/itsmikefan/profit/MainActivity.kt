package io.github.itsmikefan.profit

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import io.github.itsmikefan.profit.reminders.Reminders
import io.github.itsmikefan.profit.ui.ProFitApp
import io.github.itsmikefan.profit.ui.theme.ProFitTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ProFitTheme {
                ProFitApp(open = intent.getStringExtra(Reminders.EXTRA_OPEN))
            }
        }
    }
}
