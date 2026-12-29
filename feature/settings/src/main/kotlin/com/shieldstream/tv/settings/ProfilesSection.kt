package com.shieldstream.tv.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shieldstream.tv.model.Profile
import com.shieldstream.tv.model.ProfileManagement
import com.shieldstream.tv.model.ProfilePin
import com.shieldstream.tv.settings.profiles.PinDialog
import com.shieldstream.tv.settings.profiles.ProfileEditViewModel
import com.shieldstream.tv.settings.profiles.ProfilesUiState
import com.shieldstream.tv.settings.profiles.ProfilesViewModel
import com.shieldstream.tv.strings.localizedStringResource
import com.shieldstream.tv.ui.component.AppIcons
import com.shieldstream.tv.ui.component.ProfileAvatar
import com.shieldstream.tv.ui.theme.AppColors
import com.shieldstream.tv.ui.theme.FocusStyle
import com.shieldstream.tv.strings.R as StringsR

/** Ajustes → Perfiles: los perfiles de la app para editarlos y «Añadir perfil» (antes, en el desplegable de arriba). */
internal class ProfileRows(
    val profiles: List<Profile>,
    val activeId: String?,
    val canAdd: Boolean,
    private val lastOpened: MutableState<String?>,
    private val requester: FocusRequester,
    private val openRow: (String) -> Unit,
) {
    fun open(id: String) {
        lastOpened.value = id
        openRow(id)
    }

    fun rowModifier(id: String): Modifier = if (id == lastOpened.value) Modifier.focusRequester(requester) else Modifier

    /** Al volver de editar un perfil, el cursor vuelve a su fila. False si no se venía de uno (o ya no está). */
    fun restoreFocus(): Boolean =
        lastOpened.value != null && runCatching { requester.requestFocus() }.isSuccess
}

@Composable
internal fun rememberProfileRows(onEdit: (String) -> Unit, viewModel: ProfilesViewModel = hiltViewModel()): ProfileRows {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val ready = state as? ProfilesUiState.Ready
    val lastOpened = rememberSaveable { mutableStateOf<String?>(null) }
    val requester = remember { FocusRequester() }
    var unlocked by rememberSaveable { mutableStateOf(false) }
    var asking by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    val profiles = ready?.profiles.orEmpty()
    val active = profiles.firstOrNull { it.id == ready?.activeId }
    val manager = active?.let { ProfileManagement.profilesPin(it, profiles) }

    val pending = asking
    if (pending != null && manager != null) {
        val wrongPin = localizedStringResource(StringsR.string.settings_wrong_pin)
        PinDialog(
            title = localizedStringResource(StringsR.string.settings_management_pin),
            subtitle = localizedStringResource(StringsR.string.settings_management_pin_for, manager.name),
            error = error,
            onPin = { pin ->
                if (ProfilePin.matches(manager, pin)) {
                    unlocked = true
                    asking = null
                    error = null
                    onEdit(pending)
                } else {
                    error = wrongPin
                }
            },
            onDismiss = {
                asking = null
                error = null
            },
        )
    }
    return ProfileRows(
        profiles = profiles,
        activeId = ready?.activeId,
        canAdd = ready?.canAdd == true,
        lastOpened = lastOpened,
        requester = requester,
        openRow = { id ->
            // El perfil propio se edita sin más; los de los demás, con el PIN de administración si aún no se ha metido.
            if (manager != null && !unlocked && id != active.id) {
                error = null
                asking = id
            } else {
                onEdit(id)
            }
        },
    )
}

internal fun LazyListScope.profileItems(rows: ProfileRows) {
    item { SectionTitle(localizedStringResource(StringsR.string.topbar_profiles)) }
    items(rows.profiles, key = { "profile_" + it.id }) { profile ->
        val details = listOfNotNull(
            localizedStringResource(StringsR.string.settings_in_use).takeIf { profile.id == rows.activeId },
            localizedStringResource(StringsR.string.settings_kids).takeIf { profile.kids },
            localizedStringResource(StringsR.string.settings_pin_protected).takeIf { profile.locked },
            "Trakt".takeIf { profile.traktUser != null },
        ).joinToString(" · ")
        ProfileRow(profile.name, details, onClick = { rows.open(profile.id) }, modifier = rows.rowModifier(profile.id)) {
            ProfileAvatar(initial = profile.initial, avatar = profile.avatar, size = 38.dp, image = profile.avatarImage)
        }
    }
    if (rows.canAdd) {
        item(key = "profile_add") {
            ProfileRow(
                localizedStringResource(StringsR.string.settings_add_profile),
                details = "",
                onClick = { rows.open(ProfileEditViewModel.NEW) },
                modifier = rows.rowModifier(ProfileEditViewModel.NEW),
            ) {
                Box(Modifier.size(38.dp).background(Color.White.copy(alpha = 0.08f), CircleShape), contentAlignment = Alignment.Center) {
                    Icon(AppIcons.Add, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                }
            }
        }
    }
}

@Composable
private fun ProfileRow(
    title: String,
    details: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leading: @Composable () -> Unit,
) {
    FocusCard(modifier = modifier, onClick = onClick) { focused ->
        Row(verticalAlignment = Alignment.CenterVertically) {
            leading()
            Spacer(Modifier.width(18.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
                    color = cardTitleColor(),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (details.isNotEmpty()) {
                    Text(details, style = MaterialTheme.typography.bodyMedium, color = AppColors.TextSecondary, maxLines = 1)
                }
            }
            Icon(
                AppIcons.ChevronRight,
                contentDescription = null,
                tint = if (focused) FocusStyle.Content else Color.White.copy(alpha = 0.45f),
                modifier = Modifier.size(24.dp),
            )
        }
    }
}
