package com.shieldstream.tv.home

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.shieldstream.tv.model.Lang
import kotlinx.coroutines.delay

internal enum class VoiceProblem { NOT_HEARD, NO_PERMISSION, UNAVAILABLE }

/**
 * Dictado con el servicio de voz de la tele, dentro de la propia pantalla: en la Mi Box la ventana de dictado de Google
 * no se puede abrir desde otra app. Todo en el hilo principal, como pide [SpeechRecognizer].
 */
internal class VoiceSearch(
    private val context: Context,
    private val onText: (String) -> Unit,
    private val onProblem: (VoiceProblem) -> Unit,
) {
    var listening by mutableStateOf(false)
        private set

    /** Lo que va entendiendo mientras se habla. */
    var partial by mutableStateOf("")
        private set

    private var recognizer: SpeechRecognizer? = null

    fun start() {
        stop()
        val created = runCatching { SpeechRecognizer.createSpeechRecognizer(context) }.getOrNull()
        if (created == null) {
            onProblem(VoiceProblem.UNAVAILABLE)
            return
        }
        recognizer = created
        listening = true
        created.setRecognitionListener(Listener(created))
        runCatching { created.startListening(intent()) }.onFailure { finish(created, VoiceProblem.UNAVAILABLE) }
    }

    /** Deja de escuchar sin buscar nada. */
    fun stop() {
        val current = recognizer
        recognizer = null
        listening = false
        partial = ""
        runCatching { current?.destroy() }
    }

    fun giveUp() {
        recognizer?.let { finish(it, VoiceProblem.NOT_HEARD) }
    }

    private fun finish(from: SpeechRecognizer, problem: VoiceProblem) {
        // Un aviso atrasado de una escucha ya cerrada no cuenta.
        if (recognizer !== from) return
        stop()
        onProblem(problem)
    }

    private fun intent() = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
        .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_WEB_SEARCH)
        .putExtra(RecognizerIntent.EXTRA_LANGUAGE, if (Lang.isEnglish) "en-US" else "es-ES")
        .putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, context.packageName)
        .putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)

    private inner class Listener(private val from: SpeechRecognizer) : RecognitionListener {
        override fun onPartialResults(results: Bundle?) {
            if (recognizer === from) spokenQuery(results.texts())?.let { partial = it }
        }

        override fun onResults(results: Bundle?) {
            if (recognizer !== from) return
            val text = spokenQuery(results.texts())
            if (text == null) {
                finish(from, VoiceProblem.NOT_HEARD)
            } else {
                stop()
                onText(text)
            }
        }

        override fun onError(error: Int) {
            Log.w("VoiceSearch", "Dictado: error $error")
            finish(from, problemFor(error))
        }

        override fun onReadyForSpeech(params: Bundle?) = Unit
        override fun onBeginningOfSpeech() = Unit
        override fun onRmsChanged(rmsdB: Float) = Unit
        override fun onBufferReceived(buffer: ByteArray?) = Unit
        override fun onEndOfSpeech() = Unit
        override fun onEvent(eventType: Int, params: Bundle?) = Unit
    }

    private fun Bundle?.texts(): List<String>? = this?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
}

internal fun problemFor(error: Int): VoiceProblem = when (error) {
    SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> VoiceProblem.NOT_HEARD
    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> VoiceProblem.NO_PERMISSION
    else -> VoiceProblem.UNAVAILABLE
}

/** Lo primero que se entendió, sin el punto o la interrogación que a veces añade el dictado. */
internal fun spokenQuery(results: List<String>?): String? =
    results?.firstNotNullOfOrNull { text -> text.trim().trim('.', '?', '¿').trim().takeIf { it.isNotEmpty() } }

/** Null si esta tele no tiene servicio de voz: entonces no se enseña el micrófono. */
internal class VoiceButton(val voice: VoiceSearch, val onClick: () -> Unit)

@Composable
internal fun rememberVoiceSearch(onText: (String) -> Unit, onProblem: (VoiceProblem) -> Unit): VoiceButton? {
    val context = LocalContext.current
    if (!remember { SpeechRecognizer.isRecognitionAvailable(context) }) return null
    val currentOnText by rememberUpdatedState(onText)
    val currentOnProblem by rememberUpdatedState(onProblem)
    val voice = remember { VoiceSearch(context, { currentOnText(it) }, { currentOnProblem(it) }) }
    val askPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) voice.start() else currentOnProblem(VoiceProblem.NO_PERMISSION)
    }
    DisposableEffect(voice) { onDispose { voice.stop() } }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { voice.stop() }
    // Si el servicio no contesta nunca, no se queda «escuchando» para siempre.
    LaunchedEffect(voice.listening) {
        if (voice.listening) {
            delay(MAX_LISTENING_MS)
            voice.giveUp()
        }
    }
    return remember(voice) {
        VoiceButton(voice) {
            when {
                voice.listening -> voice.stop()
                ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED -> voice.start()
                else -> askPermission.launch(Manifest.permission.RECORD_AUDIO)
            }
        }
    }
}

private const val MAX_LISTENING_MS = 20_000L
