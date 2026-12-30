package com.shieldstream.tv.settings.profiles

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import com.shieldstream.tv.domain.ProfilePinChecker
import com.shieldstream.tv.model.Profile
import com.shieldstream.tv.strings.localizedStringResource
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import javax.inject.Inject
import com.shieldstream.tv.strings.R as StringsR

@HiltViewModel
class UnlockPinViewModel @Inject constructor(private val checker: ProfilePinChecker) : ViewModel() {
    fun attempts(profile: Profile) = checker.attempts(profile.id)

    suspend fun check(profile: Profile, pin: String): Boolean = checker.check(profile, pin)
}

/**
 * Pide el PIN de [profile] y llama a [onUnlocked] al acertarlo. Lo usan todos los sitios que piden un PIN, para que los
 * avisos y la espera tras varios fallos sean los mismos.
 */
@Composable
fun UnlockPinDialog(
    profile: Profile,
    title: String,
    subtitle: String,
    onUnlocked: () -> Unit,
    onDismiss: () -> Unit,
    viewModel: UnlockPinViewModel = hiltViewModel(),
) {
    val scope = rememberCoroutineScope()
    var attempts by remember(profile.id) { mutableStateOf(viewModel.attempts(profile)) }
    var waitMs by remember(profile.id) { mutableLongStateOf(attempts.waitMs(System.currentTimeMillis())) }
    var failedNow by remember(profile.id) { mutableStateOf(false) }
    var checking by remember { mutableStateOf(false) }
    LaunchedEffect(attempts) {
        while (true) {
            waitMs = attempts.waitMs(System.currentTimeMillis())
            if (waitMs <= 0) break
            delay(250)
        }
    }
    PinDialog(
        title = title,
        subtitle = subtitle,
        error = when {
            waitMs > 0 -> localizedStringResource(StringsR.string.settings_pin_wait, ((waitMs + 999) / 1000).toInt())
            failedNow && attempts.left == 1 -> localizedStringResource(StringsR.string.settings_wrong_pin_last)
            failedNow && attempts.left > 1 -> localizedStringResource(StringsR.string.settings_wrong_pin_left, attempts.left)
            failedNow -> localizedStringResource(StringsR.string.settings_wrong_pin)
            else -> null
        },
        enabled = !checking && waitMs <= 0,
        onPin = { pin ->
            checking = true
            scope.launch {
                val ok = viewModel.check(profile, pin)
                checking = false
                if (ok) {
                    onUnlocked()
                } else {
                    failedNow = true
                    attempts = viewModel.attempts(profile)
                    waitMs = attempts.waitMs(System.currentTimeMillis())
                }
            }
        },
        onDismiss = onDismiss,
    )
}
