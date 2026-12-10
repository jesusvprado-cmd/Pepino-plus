package com.shieldstream.tv.settings.transfer

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shieldstream.tv.strings.R as StringsR
import com.shieldstream.tv.strings.localizedStringResource
import com.shieldstream.tv.ui.component.TvButton
import com.shieldstream.tv.ui.component.onBackKey
import com.shieldstream.tv.ui.component.restartApp
import com.shieldstream.tv.ui.theme.AppColors
import com.shieldstream.tv.ui.theme.AppShapes
import com.shieldstream.tv.ui.theme.DisplayFont
import com.shieldstream.tv.ui.theme.FocusStyle
import kotlinx.coroutines.delay

/** La tele ya configurada: enseña el código que hay que escribir en la otra. */
@Composable
fun SendConfigScreen(onDone: () -> Unit, viewModel: SendConfigViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val sent by viewModel.sent.collectAsStateWithLifecycle()
    val buttonRequester = remember { FocusRequester() }
    LaunchedEffect(state::class) {
        withFrameNanos { }
        runCatching { buttonRequester.requestFocus() }
    }
    TransferFrame(
        title = localizedStringResource(StringsR.string.transfer_send_title),
        onBack = onDone,
    ) {
        when (val s = state) {
            SendUiState.Starting -> Body(localizedStringResource(StringsR.string.transfer_starting))
            is SendUiState.Ready -> {
                Body(localizedStringResource(StringsR.string.transfer_send_instructions))
                Spacer(Modifier.height(28.dp))
                Text(
                    localizedStringResource(StringsR.string.transfer_send_code_label),
                    style = MaterialTheme.typography.bodyMedium,
                    color = AppColors.TextSecondary,
                )
                Text(
                    s.session.code.chunked(3).joinToString(" "),
                    fontFamily = DisplayFont,
                    fontSize = 64.sp,
                    lineHeight = 72.sp,
                    letterSpacing = 4.sp,
                    color = Color.White,
                )
                Spacer(Modifier.height(20.dp))
                Body(localizedStringResource(StringsR.string.transfer_send_address, s.session.address))
                Spacer(Modifier.height(8.dp))
                Body(localizedStringResource(StringsR.string.transfer_send_privacy))
                if (sent) {
                    Spacer(Modifier.height(20.dp))
                    Text(
                        localizedStringResource(StringsR.string.transfer_send_done),
                        style = MaterialTheme.typography.titleMedium,
                        color = AppColors.Success,
                    )
                }
            }
            SendUiState.Expired -> Body(localizedStringResource(StringsR.string.transfer_send_expired))
            SendUiState.Error -> Body(localizedStringResource(StringsR.string.transfer_send_error), AppColors.Error)
        }
        Spacer(Modifier.height(32.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            val retry = state is SendUiState.Expired || state is SendUiState.Error
            if (retry) {
                TvButton(
                    localizedStringResource(StringsR.string.settings_retry),
                    onClick = viewModel::start,
                    modifier = Modifier.focusRequester(buttonRequester),
                )
            }
            TvButton(
                localizedStringResource(StringsR.string.settings_done),
                onClick = onDone,
                modifier = if (retry) Modifier else Modifier.focusRequester(buttonRequester),
            )
        }
    }
}

/** La tele nueva: busca otra tele de casa, pide su código y se trae la configuración. */
@Composable
fun ReceiveConfigScreen(onDone: () -> Unit, viewModel: ReceiveConfigViewModel = hiltViewModel()) {
    val peers by viewModel.peers.collectAsStateWithLifecycle()
    val state by viewModel.state.collectAsStateWithLifecycle()
    var target by remember { mutableStateOf<TransferPeer?>(null) }
    var manual by remember { mutableStateOf(false) }
    var address by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }
    val firstRequester = remember { FocusRequester() }
    val codeRequester = remember { FocusRequester() }
    val choosing = target == null && !manual
    LaunchedEffect(choosing, peers.isEmpty()) {
        withFrameNanos { }
        runCatching { if (choosing) firstRequester.requestFocus() else if (manual) firstRequester.requestFocus() else codeRequester.requestFocus() }
    }
    val context = LocalContext.current
    LaunchedEffect(state) {
        if (state == ReceiveUiState.Done) {
            delay(2_500)
            restartApp(context)
        }
    }
    val back = {
        if (choosing) onDone() else {
            target = null
            manual = false
            code = ""
            viewModel.reset()
        }
    }
    TransferFrame(title = localizedStringResource(StringsR.string.transfer_receive_title), onBack = back) {
        if (state == ReceiveUiState.Done) {
            Text(
                localizedStringResource(StringsR.string.transfer_receive_done),
                style = MaterialTheme.typography.titleLarge,
                color = AppColors.Success,
            )
            return@TransferFrame
        }
        Body(localizedStringResource(StringsR.string.transfer_receive_warning))
        Spacer(Modifier.height(24.dp))
        if (choosing) {
            Body(
                localizedStringResource(
                    if (peers.isEmpty()) StringsR.string.transfer_receive_searching else StringsR.string.transfer_receive_pick,
                ),
                Color.White,
            )
            Spacer(Modifier.height(16.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                peers.forEachIndexed { index, peer ->
                    TvButton(
                        peer.name,
                        onClick = { target = peer },
                        modifier = if (index == 0) Modifier.focusRequester(firstRequester) else Modifier,
                    )
                }
                TvButton(
                    localizedStringResource(StringsR.string.transfer_receive_manual),
                    onClick = { manual = true },
                    modifier = if (peers.isEmpty()) Modifier.focusRequester(firstRequester) else Modifier,
                )
            }
            if (peers.isEmpty()) {
                Spacer(Modifier.height(16.dp))
                Body(localizedStringResource(StringsR.string.transfer_receive_none))
            }
        } else {
            if (manual) {
                Body(localizedStringResource(StringsR.string.transfer_receive_address_title), Color.White)
                Spacer(Modifier.height(10.dp))
                TransferField(
                    value = address,
                    onValueChange = { address = it.filter { c -> c.isDigit() || c == '.' || c == ':' }.take(21) },
                    placeholder = "192.168.1.20",
                    keyboardType = KeyboardType.Uri,
                    onDone = { runCatching { codeRequester.requestFocus() } },
                    modifier = Modifier.focusRequester(firstRequester),
                )
                Spacer(Modifier.height(18.dp))
                Body(localizedStringResource(StringsR.string.transfer_receive_code_manual), Color.White)
            } else {
                Body(localizedStringResource(StringsR.string.transfer_receive_code_title, target?.name.orEmpty()), Color.White)
            }
            Spacer(Modifier.height(10.dp))
            val submit = {
                if (code.length == 6 && (target != null || address.isNotBlank())) viewModel.copy(target, address, code)
            }
            TransferField(
                value = code,
                onValueChange = {
                    code = it.filter(Char::isDigit).take(6)
                    viewModel.reset()
                },
                placeholder = "123456",
                keyboardType = KeyboardType.NumberPassword,
                onDone = submit,
                modifier = Modifier.focusRequester(codeRequester),
            )
            Spacer(Modifier.height(12.dp))
            val message = when (val s = state) {
                ReceiveUiState.Copying -> localizedStringResource(StringsR.string.transfer_receive_copying)
                is ReceiveUiState.Failed -> localizedStringResource(
                    when (s.reason) {
                        ReceiveResult.WRONG_CODE -> StringsR.string.transfer_error_wrong_code
                        ReceiveResult.LOCKED -> StringsR.string.transfer_error_locked
                        ReceiveResult.EXPIRED -> StringsR.string.transfer_error_expired
                        ReceiveResult.UNREACHABLE -> StringsR.string.transfer_error_unreachable
                        else -> StringsR.string.transfer_error_failed
                    },
                )
                else -> null
            }
            message?.let { Body(it, if (state is ReceiveUiState.Failed) AppColors.Error else AppColors.TextSecondary) }
            Spacer(Modifier.height(24.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                TvButton(
                    localizedStringResource(StringsR.string.transfer_receive_copy),
                    onClick = submit,
                    enabled = state != ReceiveUiState.Copying && code.length == 6,
                )
                TvButton(localizedStringResource(StringsR.string.transfer_back), onClick = back)
            }
        }
    }
}

@Composable
private fun TransferFrame(title: String, onBack: () -> Unit, content: @Composable () -> Unit) {
    Box(
        Modifier
            .fillMaxSize()
            .background(AppColors.Background)
            .onBackKey(enabled = true) { onBack() },
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(start = 96.dp, end = 96.dp, top = 72.dp, bottom = 48.dp),
        ) {
            Text(title, style = MaterialTheme.typography.headlineLarge, color = Color.White)
            Spacer(Modifier.height(16.dp))
            content()
        }
    }
}

@Composable
private fun Body(text: String, color: Color = AppColors.TextSecondary) {
    Text(text, style = MaterialTheme.typography.bodyLarge, color = color, modifier = Modifier.width(900.dp))
}

@Composable
private fun TransferField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    keyboardType: KeyboardType,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var focused by remember { mutableStateOf(false) }
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
        textStyle = TextStyle(color = Color.White, fontSize = 24.sp, letterSpacing = 2.sp),
        cursorBrush = SolidColor(FocusStyle.Content),
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { onDone() }),
        modifier = modifier
            .width(420.dp)
            .onFocusChanged { focused = it.isFocused },
        decorationBox = { field ->
            Box(
                Modifier
                    .fillMaxWidth()
                    .background(AppColors.Field, AppShapes.Control)
                    .border(
                        width = if (focused) 2.dp else 1.dp,
                        color = if (focused) FocusStyle.Frame else Color.White.copy(alpha = 0.2f),
                        shape = AppShapes.Control,
                    )
                    .padding(horizontal = 18.dp, vertical = 14.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (value.isEmpty()) Text(placeholder, fontSize = 24.sp, color = Color.White.copy(alpha = 0.3f))
                field()
            }
        },
    )
}
