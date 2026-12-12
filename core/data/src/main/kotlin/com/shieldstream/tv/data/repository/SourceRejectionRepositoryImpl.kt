package com.shieldstream.tv.data.repository

import android.content.Context
import com.shieldstream.tv.domain.ProfileRepository
import com.shieldstream.tv.domain.SourceRejectionRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SourceRejectionRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context,
    private val profiles: ProfileRepository,
) : SourceRejectionRepository {

    override fun rejected(titleKey: String): List<String> =
        prefs().getString(titleKey, null)?.split(SEP)?.filter { it.isNotBlank() }.orEmpty()

    override fun setRejected(titleKey: String, picks: List<String>) {
        prefs().edit().apply {
            if (picks.isEmpty()) remove(titleKey) else putString(titleKey, picks.joinToString(SEP))
        }.apply()
    }

    private fun prefs() = context.getSharedPreferences(prefsNameFor(profiles.active.value.id), Context.MODE_PRIVATE)

    companion object {
        /** Separa una fuente de otra; dentro de cada una `SourcePick` usa \u001F. */
        private const val SEP = "\u001E"

        fun prefsNameFor(profileId: String) = "source_rejections_$profileId"
    }
}
