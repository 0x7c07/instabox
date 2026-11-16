package sh.instabox.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import sh.instabox.app.ui.InstaBoxTheme
import sh.instabox.app.ui.InstaboxApp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            InstaBoxTheme {
                InstaboxApp()
            }
        }
    }
}
