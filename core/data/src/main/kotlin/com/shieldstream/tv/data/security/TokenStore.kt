package com.shieldstream.tv.data.security

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.shieldstream.tv.domain.ApiService
import dagger.hilt.android.qualifiers.ApplicationContext
import java.security.KeyStore
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class TokenStore @Inject constructor(
    @ApplicationContext context: Context,
) {
    /** Null si el almacén no se puede ni rehacer: las claves solo duran entonces hasta cerrar la app (nunca sin cifrar). */
    private val prefs: SharedPreferences? = openOrRebuild(open = { open(context) }, reset = { reset(context) })

    private fun open(context: Context): SharedPreferences {
        val masterKey = MasterKey.Builder(context)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        return EncryptedSharedPreferences.create(
            context,
            PREFS_NAME,
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
        )
    }

    private fun reset(context: Context) {
        context.deleteSharedPreferences(PREFS_NAME)
        KeyStore.getInstance("AndroidKeyStore").apply { load(null) }.deleteEntry(MasterKey.DEFAULT_MASTER_KEY_ALIAS)
    }

    private val memory = ConcurrentHashMap<String, String>()

    fun getSecret(name: String): String? =
        memory.getOrPut(name) { read(name) ?: NONE }.takeIf { it != NONE }

    /** Un valor que no se puede descifrar cuenta como vacío: se vuelve a pedir en vez de cerrar la app. */
    private fun read(name: String): String? = runCatching { prefs?.getString(name, null) }
        .onFailure { Log.w(TAG, "Clave ilegible ($name): ${it.javaClass.simpleName}") }
        .getOrNull()

    fun setSecret(name: String, value: String?) {
        prefs?.edit()?.apply { if (value == null) remove(name) else putString(name, value) }?.apply()
        memory[name] = value ?: NONE
    }

    fun seedOnce(name: String, value: String) {
        val flag = "seeded_$name"
        if (runCatching { prefs?.getBoolean(flag, false) }.getOrNull() == true) return
        if (getSecret(name).isNullOrBlank() && value.isNotBlank()) setSecret(name, value)
        prefs?.edit()?.putBoolean(flag, true)?.apply()
    }

    var token: String?
        get() = getSecret(RD_TOKEN)
        set(value) = setSecret(RD_TOKEN, value)

    val tmdbKey: String? get() = getSecret(TMDB_KEY)
    val subdlKey: String? get() = getSecret(SUBDL_KEY)

    companion object {
        const val RD_TOKEN = "rd_token"
        const val TMDB_KEY = "tmdb_key"
        const val SUBDL_KEY = "subdl_key"

        fun keyNameFor(service: ApiService): String = when (service) {
            ApiService.REAL_DEBRID -> RD_TOKEN
            ApiService.TMDB -> TMDB_KEY
            ApiService.SUBDL -> SUBDL_KEY
            ApiService.AIOSTREAMS -> "aiostreams_url"
            ApiService.TORBOX -> "torbox_key"
            ApiService.PREMIUMIZE -> "premiumize_key"
            ApiService.ALLDEBRID -> "alldebrid_key"
            ApiService.DEBRID_LINK -> "debridlink_key"
            ApiService.OFFCLOUD -> "offcloud_key"
        }
        /**
         * Abre el almacén. El de Android falla a veces de paso, así que se insiste antes de darlo por dañado; solo
         * entonces se borra y se crea vacío (la app abre y pide las claves, en vez de cerrarse siempre al arrancar).
         */
        internal fun <T : Any> openOrRebuild(open: () -> T, reset: () -> Unit, pauseMs: Long = OPEN_PAUSE_MS): T? {
            repeat(OPEN_ATTEMPTS) { attempt ->
                if (attempt > 0) Thread.sleep(pauseMs)
                runCatching(open)
                    .onSuccess { return it }
                    .onFailure { Log.w(TAG, "No se abre el almacén de claves: ${it.javaClass.simpleName}") }
            }
            Log.e(TAG, "Almacén de claves dañado: se rehace vacío")
            runCatching(reset)
            return runCatching(open).getOrNull()
        }

        private const val TAG = "TokenStore"
        private const val OPEN_ATTEMPTS = 3
        private const val OPEN_PAUSE_MS = 250L
        private const val PREFS_NAME = "secure_prefs"
        private const val NONE = "\u0000"
    }
}
