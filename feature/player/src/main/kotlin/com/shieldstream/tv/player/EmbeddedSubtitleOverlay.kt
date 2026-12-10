package com.shieldstream.tv.player

import androidx.annotation.OptIn
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.Player
import androidx.media3.common.text.CueGroup
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.SubtitleView
import com.shieldstream.tv.model.SubtitleAppearance

/**
 * Subtítulos de la película (los que trae el archivo) a pantalla completa. El SubtitleView propio del reproductor
 * solo ocupa la zona de la imagen, así que en películas panorámicas el texto salía más pequeño y encima de la banda
 * negra, distinto del ejemplo de los ajustes de subtítulos, que ocupa toda la pantalla. Aquí los dos coinciden.
 */
@OptIn(UnstableApi::class)
@Composable
internal fun EmbeddedSubtitleOverlay(
    player: Player,
    appearance: SubtitleAppearance,
    modifier: Modifier = Modifier,
) {
    var view by remember { mutableStateOf<SubtitleView?>(null) }
    AndroidView(
        factory = { ctx -> SubtitleView(ctx).also { view = it } },
        modifier = modifier.fillMaxSize(),
        update = { it.applySubtitleAppearance(appearance) },
    )
    DisposableEffect(player, view) {
        val v = view ?: return@DisposableEffect onDispose { }
        v.setCues(player.currentCues.cues)
        val listener = object : Player.Listener {
            override fun onCues(cueGroup: CueGroup) {
                v.setCues(cueGroup.cues)
            }
        }
        player.addListener(listener)
        onDispose {
            player.removeListener(listener)
            v.setCues(emptyList())
        }
    }
}
