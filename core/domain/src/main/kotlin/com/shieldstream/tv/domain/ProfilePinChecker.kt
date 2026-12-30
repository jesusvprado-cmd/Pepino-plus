package com.shieldstream.tv.domain

import com.shieldstream.tv.model.PinAttempts
import com.shieldstream.tv.model.Profile

/** Único sitio donde se comprueba un PIN: cuenta los fallos y obliga a esperar tras varios. */
interface ProfilePinChecker {
    fun attempts(profileId: String): PinAttempts

    /** True si es el PIN del perfil. Durante la espera devuelve false sin comprobarlo ni contar otro fallo. */
    suspend fun check(profile: Profile, pin: String): Boolean
}
