package com.shieldstream.tv.ui.component

import androidx.compose.foundation.focusGroup
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties

/**
 * Fila horizontal de carátulas o tarjetas: ◀ en la primera y ▶ en la última no hacen nada. Sin esto, en una fila corta
 * (las que no dan la vuelta) el mando buscaba algo a ese lado y el cursor saltaba a otra fila.
 * Arriba y abajo siguen saliendo de la fila con normalidad.
 */
@OptIn(ExperimentalComposeUiApi::class)
fun Modifier.keepHorizontalFocus(): Modifier = this
    .focusProperties {
        exit = { direction ->
            if (direction == FocusDirection.Left || direction == FocusDirection.Right) FocusRequester.Cancel
            else FocusRequester.Default
        }
    }
    .focusGroup()
