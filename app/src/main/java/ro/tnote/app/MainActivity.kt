package ro.tnote.app

import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import ro.tnote.app.ui.security.LockScreen
import javax.inject.Inject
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
    @Inject lateinit var appLock: ro.tnote.app.security.AppLock

    override fun onStart() { super.onStart(); appLock.onForeground() }
    override fun onStop() { appLock.onBackground(); super.onStop() }

    /** Ascunde continutul in lista de aplicatii recente. */
    private fun applyRecentsPrivacy(hide: Boolean) {
        if (Build.VERSION.SDK_INT >= 33) setRecentsScreenshotEnabled(!hide)
        else if (hide) window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        else window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        ro.tnote.app.alarm.DeepLink.fromIntent(intent)
        ro.tnote.app.share.ShareIntake.handle(intent)
    }

    @OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // fundal mereu inchis => iconite deschise in barele de sistem
        enableEdgeToEdge(
            statusBarStyle = androidx.activity.SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = androidx.activity.SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        ro.tnote.app.alarm.DeepLink.fromIntent(intent)
        ro.tnote.app.share.ShareIntake.handle(intent)
        setContent {
            val vm: AppViewModel = hiltViewModel()
            val s by vm.settings.collectAsState()
            val locked by vm.lock.locked.collectAsState()
            val ready by vm.lock.ready.collectAsState()
            LaunchedEffect(s.hideRecents) { applyRecentsPrivacy(s.hideRecents) }
            TNoteTheme(s.theme, s.accent) {
                if (ready) {
                    val epoch by vm.restoreEvents.epoch.collectAsState()
                    val prompt by vm.showRestorePrompt.collectAsState()
                    val backupVm: ro.tnote.app.ui.backup.BackupViewModel = androidx.hilt.navigation.compose.hiltViewModel()
                    val importUri by ro.tnote.app.share.ShareIntake.importUri.collectAsState()
                    LaunchedEffect(importUri) {
                        importUri?.let { backupVm.loadForImport(it); ro.tnote.app.share.ShareIntake.importUri.value = null }
                    }
                    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                        androidx.compose.runtime.key(epoch) {
                            TNoteRoot(widthClass = calculateWindowSizeClass(this@MainActivity).widthSizeClass)
                        }
                        if (locked) LockScreen(onUnlocked = vm.lock::unlock)
                        else {
                            val askNotif = ro.tnote.app.ui.common.rememberNotificationPermission()
                            LaunchedEffect(Unit) { askNotif() }
                            ro.tnote.app.ui.backup.FirstRunPrompt(prompt, backupVm) { vm.showRestorePrompt.value = false }
                            ro.tnote.app.ui.backup.BackupDialogs(backupVm)
                        }
                    }
                } else Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background))
            }
        }
    }
}
