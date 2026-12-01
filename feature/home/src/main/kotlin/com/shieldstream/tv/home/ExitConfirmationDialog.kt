package com.shieldstream.tv.home

import androidx.compose.runtime.Composable
import com.shieldstream.tv.strings.R as StringsR
import com.shieldstream.tv.strings.localizedStringResource
import com.shieldstream.tv.ui.component.ActionMenuDialog
import com.shieldstream.tv.ui.component.ActionMenuItem
import com.shieldstream.tv.ui.component.LineIcons

/**
 * Atrás en el menú de arriba: salir de la app. También lleva a Ajustes ([onOpenSettings]; null en perfiles infantiles):
 * así hay un segundo camino además del desplegable del perfil (en la versión 54, con el desplegable roto, no había otro).
 */
@Composable
fun ExitConfirmationDialog(
    onDismiss: () -> Unit,
    onExit: () -> Unit,
    onOpenSettings: (() -> Unit)? = null,
) = ActionMenuDialog(
    title = localizedStringResource(StringsR.string.home_exit_title),
    onDismiss = onDismiss,
    scrimAlpha = 0.94f,
    actions = listOfNotNull(
        ActionMenuItem(localizedStringResource(StringsR.string.home_cancel), LineIcons.Close, onDismiss),
        onOpenSettings?.let { open ->
            ActionMenuItem(localizedStringResource(StringsR.string.common_settings), LineIcons.Settings) {
                onDismiss()
                open()
            }
        },
        ActionMenuItem(localizedStringResource(StringsR.string.home_exit_confirm), LineIcons.Exit, onExit),
    ),
)
