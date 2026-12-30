package com.shieldstream.tv.model

data class Profile(
    val id: String,
    val name: String,
    val avatar: Int,
    val traktUser: String? = null,
    val pinHash: String? = null,
    val kids: Boolean = false,
    val spanishFirst: Boolean = kids || !Lang.isEnglish,
    val spanishOnlySources: Boolean = kids,
    val hiddenCategories: Set<String> = Category.DEFAULT_HIDDEN,
    val subtitlePreference: SubtitlePreference = SubtitlePreference.OFF,
    val subtitleAppearance: SubtitleAppearance = SubtitleAppearance(),
    val experimentalSubtitleSync: Boolean = true,
    val matchContentFrameRate: Boolean = true,
    /** Acento de la app para este perfil (progreso, focos, indicadores). */
    val theme: ProfileTheme = ProfileTheme.BAMBI,
    /** Icono de perfil (URL de imagen). Sin él, la inicial sobre el color de [avatar]. */
    val avatarImage: String? = null,
) {
    val initial: String get() = name.trim().firstOrNull()?.uppercase() ?: "?"

    val locked: Boolean get() = pinHash != null

    companion object {
        const val MAX = 5

        const val DEFAULT_ID = "default"
    }
}

/** Acentos disponibles para la estética de cada perfil. */
enum class ProfileTheme(
    val accent: Long,
    val accentDark: Long,
    val onAccent: Long = 0xFFFFFFFF,
) {
    BAMBI(0xFFA3D395, 0xFF268332, onAccent = 0xFF0D1F08), // verde pepino, más suave que el de Pepino IPTV (a petición del dueño: el A6EE90 era chillón)
    OCEAN(0xFF2F80ED, 0xFF1B4C95),
    FOREST(0xFFE50914, 0xFF8C0610), // rojo
    GOLD(0xFFF2C94C, 0xFFC08A12, onAccent = 0xFF1A1A1A),
    VIOLET(0xFF9B51E0, 0xFF5B2A8C),
    ROSE(0xFFEB5794, 0xFF9B2459),
}

object ProfilePin {
    const val LENGTH = 4

    /** Vueltas de PBKDF2: medio segundo en una Mi Box 4 (medido). Por eso [hash] y [matches] van fuera del hilo principal. */
    private const val ITERATIONS = 40_000
    private const val PREFIX = "pbkdf2"

    /** «pbkdf2:vueltas:sal:resultado», con una sal al azar: dos perfiles con el mismo PIN no se parecen. */
    fun hash(pin: String): String {
        val salt = ByteArray(16).also { java.security.SecureRandom().nextBytes(it) }
        return listOf(PREFIX, ITERATIONS.toString(), salt.hex(), derive(pin, salt, ITERATIONS).hex()).joinToString(":")
    }

    fun matches(profile: Profile, pin: String): Boolean {
        val stored = profile.pinHash ?: return true
        if (isOldFormat(profile)) return sameText(stored, oldHash(profile.id, pin))
        val parts = stored.split(':')
        val iterations = parts.getOrNull(1)?.toIntOrNull()?.takeIf { it in 1..1_000_000 }
        val salt = parts.getOrNull(2)?.bytesFromHex()?.takeIf { it.isNotEmpty() }
        if (parts.size != 4 || parts[0] != PREFIX || iterations == null || salt == null) return false
        return sameText(parts[3], derive(pin, salt, iterations).hex())
    }

    /** PIN guardado antes de la 2.277 (un SHA-256 sin sal): sigue valiendo y se pasa al formato nuevo al acertarlo. */
    fun isOldFormat(profile: Profile): Boolean = profile.pinHash != null && ':' !in profile.pinHash

    internal fun oldHash(profileId: String, pin: String): String =
        java.security.MessageDigest.getInstance("SHA-256").digest("bambi-pin:$profileId:$pin".toByteArray()).hex()

    private fun derive(pin: String, salt: ByteArray, iterations: Int): ByteArray =
        javax.crypto.SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            .generateSecret(javax.crypto.spec.PBEKeySpec(pin.toCharArray(), salt, iterations, 256))
            .encoded

    private fun sameText(a: String, b: String): Boolean =
        java.security.MessageDigest.isEqual(a.toByteArray(), b.toByteArray())

    private fun ByteArray.hex(): String = joinToString("") { "%02x".format(it) }

    private fun String.bytesFromHex(): ByteArray? =
        if (length % 2 != 0) null else runCatching { chunked(2).map { it.toInt(16).toByte() }.toByteArray() }.getOrNull()
}

/** Fallos seguidos al meter el PIN de un perfil y hasta cuándo hay que esperar para volver a probar. */
data class PinAttempts(val failures: Int = 0, val blockedUntil: Long = 0L) {
    /** Lo que falta para poder probar. Nunca más que la espera que toca, aunque el reloj de la tele haya cambiado. */
    fun waitMs(now: Long): Long = (blockedUntil - now).coerceIn(0L, waitAfter(failures))

    fun failed(now: Long): PinAttempts = (failures + 1).let { PinAttempts(it, now + waitAfter(it)) }

    /** Fallos que quedan antes de la primera espera. */
    val left: Int get() = (FREE_FAILURES - failures).coerceAtLeast(0)

    companion object {
        const val FREE_FAILURES = 5

        /** Cinco fallos sin espera; después 30 s, 1 min, 2 min y 5 min por cada fallo más. */
        fun waitAfter(failures: Int): Long = when {
            failures < FREE_FAILURES -> 0L
            failures == FREE_FAILURES -> 30_000L
            failures == FREE_FAILURES + 1 -> 60_000L
            failures == FREE_FAILURES + 2 -> 120_000L
            else -> 300_000L
        }
    }
}

object ProfileManagement {
    fun pinProfile(profiles: List<Profile>): Profile? =
        profiles.firstOrNull { !it.kids && it.locked } ?: profiles.firstOrNull { it.locked }

    /**
     * Ajustes pide el PIN de administración si algún perfil tiene PIN (desde Ajustes se cambian claves y fuentes, y se
     * puede restaurar una copia que reescribe los perfiles y sus PIN). No lo pide en un perfil de adulto con PIN: para
     * entrar en él ya se pidió.
     */
    fun settingsNeedPin(active: Profile, profiles: List<Profile>): Boolean =
        pinProfile(profiles) != null && !(active.locked && !active.kids)

    /**
     * PIN que falta para tocar los perfiles de los demás desde Ajustes: quien entró con el PIN de su propio perfil no ha
     * metido el de administración. Null si no hace falta más (sin PIN, ya metido, o es quien administra).
     */
    fun profilesPin(active: Profile, profiles: List<Profile>): Profile? =
        pinProfile(profiles)?.takeIf { active.locked && !active.kids && it.id != active.id }

    /** En los perfiles infantiles no se ofrece Ajustes, salvo que todos lo sean (si no, no habría forma de entrar). */
    fun settingsVisible(active: Profile, profiles: List<Profile>): Boolean =
        !active.kids || profiles.none { !it.kids }
}

object ProfileAvatars {
    val colors: List<Pair<Long, Long>> = listOf(
        0xFFE50914 to 0xFF8C0610, // rojo
        0xFF2F80ED to 0xFF1B4C95, // azul
        0xFF27AE60 to 0xFF14683A, // verde
        0xFFF2C94C to 0xFFC08A12, // amarillo
        0xFF9B51E0 to 0xFF5B2A8C, // morado
        0xFFF2994A to 0xFFB45A17, // naranja
        0xFF56CCF2 to 0xFF2179A0, // celeste
        0xFFEB5794 to 0xFF9B2459, // rosa
        0xFF6FCF97 to 0xFF2F7F57, // menta
        0xFF828282 to 0xFF3D3D3D, // gris
    )

    fun safe(index: Int): Int = index.mod(colors.size)
}
