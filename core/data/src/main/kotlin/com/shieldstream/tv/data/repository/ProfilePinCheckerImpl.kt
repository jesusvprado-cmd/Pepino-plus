package com.shieldstream.tv.data.repository

import android.content.Context
import com.shieldstream.tv.domain.ProfilePinChecker
import com.shieldstream.tv.domain.ProfileRepository
import com.shieldstream.tv.model.PinAttempts
import com.shieldstream.tv.model.Profile
import com.shieldstream.tv.model.ProfilePin
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ProfilePinCheckerImpl @Inject constructor(
    @ApplicationContext context: Context,
    private val profiles: ProfileRepository,
) : ProfilePinChecker {

    // En disco: cerrar y abrir la app no quita la espera.
    private val prefs = context.getSharedPreferences("pin_attempts", Context.MODE_PRIVATE)
    private val mutex = Mutex()

    override fun attempts(profileId: String): PinAttempts =
        PinAttempts(prefs.getInt("$profileId.failures", 0), prefs.getLong("$profileId.until", 0L))

    override suspend fun check(profile: Profile, pin: String): Boolean = mutex.withLock {
        withContext(Dispatchers.Default) {
            val before = attempts(profile.id)
            if (before.waitMs(System.currentTimeMillis()) > 0) return@withContext false
            val ok = ProfilePin.matches(profile, pin)
            if (ok) {
                prefs.edit().remove("${profile.id}.failures").remove("${profile.id}.until").apply()
                if (ProfilePin.isOldFormat(profile)) upgrade(profile, pin)
            } else {
                val after = before.failed(System.currentTimeMillis())
                prefs.edit().putInt("${profile.id}.failures", after.failures).putLong("${profile.id}.until", after.blockedUntil).apply()
            }
            ok
        }
    }

    private suspend fun upgrade(profile: Profile, pin: String) {
        val hash = ProfilePin.hash(pin)
        withContext(Dispatchers.Main) {
            // Sobre lo guardado ahora, no sobre la copia que llegó: así no se pisa ningún otro cambio del perfil.
            profiles.profiles.value.firstOrNull { it.id == profile.id && it.pinHash == profile.pinHash }
                ?.let { profiles.save(it.copy(pinHash = hash)) }
        }
    }
}
