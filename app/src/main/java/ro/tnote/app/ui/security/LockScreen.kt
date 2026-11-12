package ro.tnote.app.ui.security

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.ui.graphics.Color


import android.content.Context
import android.content.ContextWrapper
import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import ro.tnote.app.R
import ro.tnote.app.security.AppLock
import javax.inject.Inject

@HiltViewModel
class LockViewModel @Inject constructor(val lock: AppLock) : ViewModel()

private fun Context.findActivity(): FragmentActivity? {
    var c = this
    while (c is ContextWrapper) { if (c is FragmentActivity) return c; c = c.baseContext }
    return null
}

fun biometricAvailable(ctx: Context): Boolean =
    BiometricManager.from(ctx).canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK) == BiometricManager.BIOMETRIC_SUCCESS

fun showBiometric(ctx: Context, title: String, negative: String, onSuccess: () -> Unit) {
    val act = ctx.findActivity() ?: return
    val prompt = BiometricPrompt(
        act, ContextCompat.getMainExecutor(ctx),
        object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) = onSuccess()
        },
    )
    prompt.authenticate(
        BiometricPrompt.PromptInfo.Builder()
            .setTitle(title).setNegativeButtonText(negative)
            .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_WEAK).build(),
    )
}

/** Ecran de blocare cu PIN si amprenta. onCancel != null => poate fi inchis (poarta pentru cos). */
@Composable
fun LockScreen(onUnlocked: () -> Unit, onCancel: (() -> Unit)? = null, vm: LockViewModel = hiltViewModel()) {
    val ctx = LocalContext.current
    val cfg = vm.lock.config
    var pin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf(false) }
    var failures by remember { mutableIntStateOf(0) }
    var blockedUntil by remember { mutableStateOf(0L) }
    var now by remember { mutableStateOf(SystemClock.elapsedRealtime()) }
    val useBio = cfg.biometricEnabled && remember { biometricAvailable(ctx) }
    val title = stringResource(R.string.unlock_title)
    val usePin = stringResource(R.string.use_pin)

    if (onCancel != null) BackHandler(onBack = onCancel)
    LaunchedEffect(Unit) {
        if (useBio) { delay(250); showBiometric(ctx, title, usePin, onUnlocked) }
    }
    LaunchedEffect(blockedUntil) {
        while (SystemClock.elapsedRealtime() < blockedUntil) { now = SystemClock.elapsedRealtime(); delay(500) }
        now = SystemClock.elapsedRealtime()
    }
    val blocked = now < blockedUntil

    fun press(d: String) {
        if (blocked || pin.length >= cfg.pinLength) return
        error = false
        pin += d
        if (pin.length == cfg.pinLength) {
            if (vm.lock.verify(pin)) onUnlocked()
            else {
                error = true; pin = ""; failures++
                if (failures >= 5) { blockedUntil = SystemClock.elapsedRealtime() + 30_000; failures = 0 }
            }
        }
    }

    val tc = ro.tnote.app.ui.theme.T.colors
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 32.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
        ) {
            Box(
                Modifier.size(72.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(22.dp)).background(MaterialTheme.colorScheme.surfaceVariant)
                    .border(1.dp, tc.border, androidx.compose.foundation.shape.RoundedCornerShape(22.dp)),
                contentAlignment = Alignment.Center,
            ) { Text("T", style = MaterialTheme.typography.headlineLarge, fontSize = 36.sp, color = MaterialTheme.colorScheme.primary) }
            Text(stringResource(R.string.welcome_back), style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(top = 18.dp))
            Text(stringResource(R.string.unlock_hint), fontSize = 14.sp, color = tc.muted, modifier = Modifier.padding(top = 6.dp))
            Row(Modifier.padding(top = 28.dp, bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                repeat(cfg.pinLength) { i ->
                    if (i < pin.length) Box(Modifier.size(14.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary))
                    else Box(Modifier.size(14.dp).clip(CircleShape).border(2.dp, Color(0xFF4A5160), CircleShape))
                }
            }
            Text(
                when {
                    blocked -> stringResource(R.string.pin_blocked, ((blockedUntil - now) / 1000).toInt() + 1)
                    error -> stringResource(R.string.pin_wrong)
                    else -> " "
                },
                color = MaterialTheme.colorScheme.error, fontSize = 13.sp, modifier = Modifier.padding(bottom = 16.dp),
            )
            listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9")).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(24.dp), modifier = Modifier.padding(vertical = 8.dp)) {
                    row.forEach { Key(it) { press(it) } }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(24.dp), modifier = Modifier.padding(vertical = 8.dp)) {
                Box(Modifier.size(76.dp), contentAlignment = Alignment.Center) {
                    if (useBio) Box(
                        Modifier.size(76.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f))
                            .clickable { showBiometric(ctx, title, usePin, onUnlocked) },
                        contentAlignment = Alignment.Center,
                    ) { Icon(Icons.Filled.Fingerprint, stringResource(R.string.biometric), Modifier.size(32.dp), tint = MaterialTheme.colorScheme.primary) }
                }
                Key("0") { press("0") }
                Box(Modifier.size(76.dp).clip(CircleShape).clickable { pin = pin.dropLast(1) }, contentAlignment = Alignment.Center) {
                    Icon(Icons.AutoMirrored.Filled.Backspace, stringResource(R.string.delete), tint = Color(0xFFC9CFD9))
                }
            }
            if (onCancel != null) TextButton(onCancel, Modifier.padding(top = 12.dp)) { Text(stringResource(R.string.cancel)) }
        }
    }
}

@Composable
private fun Key(label: String, onClick: () -> Unit) {
    Box(
        Modifier.size(76.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Text(label, fontSize = 28.sp, color = MaterialTheme.colorScheme.onSurface) }
}
