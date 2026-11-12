package ro.tnote.app

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.hilt.navigation.compose.hiltViewModel
import dagger.hilt.android.AndroidEntryPoint
import ro.tnote.app.ui.AppViewModel
import ro.tnote.app.ui.navigation.TNoteRoot
import ro.tnote.app.ui.theme.TNoteTheme

@AndroidEntryPoint
class MainActivity : AppCompatActivity() {
    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        ro.tnote.app.alarm.DeepLink.fromIntent(intent)
    }

    @OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        ro.tnote.app.alarm.DeepLink.fromIntent(intent)
        setContent {
            val vm: AppViewModel = hiltViewModel()
            val s by vm.settings.collectAsState()
            TNoteTheme(s.theme, s.accent) {
                TNoteRoot(widthClass = calculateWindowSizeClass(this).widthSizeClass)
            }
        }
    }
}
