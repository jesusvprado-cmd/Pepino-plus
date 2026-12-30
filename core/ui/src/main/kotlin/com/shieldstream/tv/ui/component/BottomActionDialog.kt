package com.shieldstream.tv.ui.component


import com.shieldstream.tv.ui.theme.AppColors

import com.shieldstream.tv.ui.theme.FocusStyle

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.background
import com.shieldstream.tv.ui.theme.LocalLightweightUi
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.widthIn
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.focus.focusProperties
import androidx.compose.foundation.focusGroup
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun BottomActionDialog(
    title: String,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    scrimAlpha: Float = 0.82f,
    bottomPadding: Dp = 44.dp,
    consumeOpeningKeyRelease: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    Box(
        modifier
            .fillMaxSize()
            // Se oscurece más hacia abajo, donde va el menú; arriba se sigue intuyendo la pantalla de detrás.
            .background(
                Brush.verticalGradient(
                    0f to Color.Black.copy(alpha = scrimAlpha * 0.75f),
                    0.55f to Color.Black.copy(alpha = scrimAlpha),
                    1f to Color.Black.copy(alpha = (scrimAlpha + 0.14f).coerceAtMost(1f)),
                ),
            )
            .then(if (consumeOpeningKeyRelease) Modifier.consumeInitialConfirmationKeyUp() else Modifier)
            .onBackKey(enabled = true, onBack = onDismiss),
        // En el centro, como los demás menús (antes abajo del todo).
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier,
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Text(
                text = title,
                color = Color.White,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Normal),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier.widthIn(max = 640.dp),
            )
            content()
        }
    }
}

data class ActionMenuItem(
    val text: String,
    val icon: ImageVector?,
    val onClick: () -> Unit,
)

/**
 * Standard bottom action menu. [consumeOpeningKeyRelease] is only for menus opened by long-press;
 * normal-click menus must deliver their first intentional OK press.
 */
@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable
fun ActionMenuDialog(
    title: String,
    actions: List<ActionMenuItem>,
    onDismiss: () -> Unit,
    scrimAlpha: Float = 0.82f,
    consumeOpeningKeyRelease: Boolean = false,
    /** Ancho fijo para menús cortos (salir): sin él, el justo para el texto (entre 260 y 560 dp). */
    width: androidx.compose.ui.unit.Dp? = null,
    /** Sin título en los menús de una carátula: el título ya se ve detrás (con el fondo menos oscuro). */
    showTitle: Boolean = true,
) {
    val firstActionRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        firstActionRequester.requestFocusWithRetry()
    }
    // Pepino+: panel en el centro con las opciones en lista; la que tiene el cursor, en verde sobre un velo suave
    // (sin la raya verde de antes: con el velo y el texto en verde ya se ve de sobra).
    Box(
        Modifier
            .fillMaxSize()
            // Sin caja, el fondo tiene que oscurecer lo bastante para leer las opciones sobre cualquier imagen.
            .background(Color.Black.copy(alpha = scrimAlpha.coerceAtLeast(MinScrim)))
            .then(if (consumeOpeningKeyRelease) Modifier.consumeInitialConfirmationKeyUp() else Modifier)
            .onBackKey(enabled = true, onBack = onDismiss),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier
                // Ajustado al texto: antes medía al menos 380 dp y las opciones lo estiraban hasta 560, y sobraba
                // mucho hueco a la derecha.
                .then(
                    if (width != null) Modifier.width(width)
                    else Modifier.widthIn(min = 260.dp, max = 560.dp).width(androidx.compose.foundation.layout.IntrinsicSize.Max),
                )
                // El cursor no sale del menú: antes ▼ podía caer en una carátula de detrás con el menú aún abierto.
                // Solo con las flechas: la pantalla de detrás sí puede recuperar el cursor al cerrar el menú.
                .focusProperties { exit = { if (it in MenuTrappedDirections) FocusRequester.Cancel else FocusRequester.Default } }
                .focusGroup()
                // Sin caja ni borde (a petición del dueño, como la pantalla de salir y el menú del perfil).
                .padding(horizontal = 24.dp, vertical = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (showTitle) {
                Text(
                    text = title,
                    color = Color.White,
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Normal),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(bottom = 16.dp),
                )
            }
            actions.forEachIndexed { index, action ->
                MenuOption(
                    text = action.text,
                    icon = action.icon,
                    onClick = action.onClick,
                    modifier = if (index == 0) Modifier.focusRequester(firstActionRequester) else Modifier,
                )
            }
        }
    }
}

private val MenuTrappedDirections = listOf(
    FocusDirection.Up, FocusDirection.Down, FocusDirection.Left, FocusDirection.Right, FocusDirection.Next, FocusDirection.Previous,
)

/**
 * Opción de un menú: solo texto, centrado (sin iconos, a petición del dueño: parecían de plantilla); con el cursor, en
 * verde sobre el globo suave de [FocusStyle.Fill]. [icon] se ignora: se mantiene para no cambiar las llamadas.
 */
@Suppress("UNUSED_PARAMETER")
@Composable
fun MenuOption(
    text: String,
    icon: ImageVector?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var focused by remember { mutableStateOf(false) }
    Box(
        contentAlignment = Alignment.Center,
        // El globo se ajusta al texto (a petición del dueño: a todo el ancho del menú quedaba demasiado largo), como
        // los botones de la pantalla de salir.
        modifier = modifier
            .widthIn(min = 160.dp)
            .height(52.dp)
            .background(if (focused) FocusStyle.Fill else Color.Transparent, com.shieldstream.tv.ui.theme.AppShapes.Pill)
            .onFocusChanged { focused = it.isFocused }
            .tvClickable(onClick = onClick)
            .padding(horizontal = 24.dp),
    ) {
        Text(
            text = text,
            color = if (focused) FocusStyle.Content else Color.White,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Oscurecido mínimo de los menús sin caja. */
private const val MinScrim = 0.92f

/**
 * Tarjeta de acción estilo Bambi: ancha para que el texto quepa entero en dos líneas ("Marcar como visto",
 * "Reproducir episodio"), y al enfocarla pasa a blanco con el contenido en negro y crece un poco.
 */
@Composable
fun ActionDockCard(
    text: String,
    icon: ImageVector?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var focused by remember { mutableStateOf(false) }
    val scale = if (LocalLightweightUi.current) {
        if (focused) FocusStyle.Scale else 1f
    } else {
        animateFloatAsState(if (focused) FocusStyle.Scale else 1f, label = "actionCardScale").value
    }
    val content = if (focused) FocusStyle.Content else Color.White
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier
            .width(156.dp)
            .height(104.dp)
            .onFocusChanged { focused = it.isFocused }
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(ActionCardShape)
            .background(if (focused) FocusStyle.Fill else Color.White.copy(alpha = 0.10f))
            .border(1.dp, if (focused) Color.Transparent else Color.White.copy(alpha = 0.14f), ActionCardShape)
            .tvClickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = content, modifier = Modifier.size(28.dp))
            Spacer(Modifier.height(8.dp))
        }
        Text(
            text = text,
            color = content,
            fontSize = 15.sp,
            lineHeight = 19.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private val ActionCardShape = RoundedCornerShape(14.dp)
