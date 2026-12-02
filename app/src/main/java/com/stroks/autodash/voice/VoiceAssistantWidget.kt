package com.stroks.autodash.voice

import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.car.app.CarContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.util.Locale

data class VoiceState(val listening: Boolean = false, val level: Float = 0f, val lastText: String = "")

/**
 * Asistente de voz.
 *
 * Límite honesto: en Android Auto NO hay micrófono "del estéreo" al
 * que se acceda directo desde Car App Library, ni palabra de
 * activación ("OK Google") propia. Lo que sí se puede:
 *  1. Bot "Voz" -> Intent.ACTION_VOICE_COMMAND (asistente del sistema).
 *  2. SpeechRecognizer en el teléfono (usa su micrófono / el del auto
 *     por Bluetooth si el audio está ruteado ahí) con waveform animada
 *     en el Surface (el renderer lee VoiceState.level).
 *
 * Los comandos (llamar, navegar, cambiar música) se resuelven con el
 * texto reconocido en onResults(): aquí se implementan los 3 básicos
 * y el resto se delega al asistente del sistema.
 */
class VoiceAssistantWidget(private val carContext: CarContext) {

    private val _state = MutableStateFlow(VoiceState())
    val state: StateFlow<VoiceState> = _state

    private var recognizer: SpeechRecognizer? = null

    /** Vía 1 (recomendada en el auto): asistente del sistema. */
    fun startVoiceCommand() {
        val intent = Intent(Intent.ACTION_VOICE_COMMAND).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            carContext.startActivity(intent)
        } catch (_: Exception) {
            // Sin asistente de sistema: cae al reconocedor propio.
            startListening()
        }
    }

    /** Vía 2: SpeechRecognizer propio, con nivel de audio para la onda. */
    fun startListening() {
        if (!SpeechRecognizer.isRecognitionAvailable(carContext)) {
            startVoiceCommand()
            return
        }
        stopListening()
        val sr = SpeechRecognizer.createSpeechRecognizer(carContext)
        recognizer = sr
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale("es", "MX").toLanguageTag())
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        }
        sr.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) { _state.value = VoiceState(listening = true) }
            override fun onBeginningOfSpeech() { _state.value = _state.value.copy(listening = true) }
            override fun onRmsChanged(rmsdB: Float) {
                _state.value = _state.value.copy(level = (rmsdB / 10f).coerceIn(0f, 1f))
            }
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() { _state.value = _state.value.copy(listening = false) }
            override fun onError(error: Int) { _state.value = VoiceState(listening = false) }
            override fun onResults(results: Bundle?) {
                val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull().orEmpty()
                _state.value = VoiceState(listening = false, lastText = text)
                handleCommand(text)
            }
            override fun onPartialResults(partialResults: Bundle?) {}
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        try { sr.startListening(intent) } catch (_: Exception) { _state.value = VoiceState() }
    }

    fun stopListening() {
        try { recognizer?.stopListening(); recognizer?.destroy() } catch (_: Exception) { }
        recognizer = null
        _state.value = VoiceState()
    }

    /** Comandos rápidos mínimos. El resto va al asistente del sistema. */
    private fun handleCommand(text: String) {
        val t = text.lowercase(Locale("es", "MX"))
        when {
            "casa" in t -> {
                carContext.startActivity(
                    Intent(Intent.ACTION_VIEW, android.net.Uri.parse("google.navigation:q=Casa")).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                )
            }
            "llama" in t || "llamar" in t -> startVoiceCommand() // delega: necesita contacto
            "música" in t || "musica" in t || "spotify" in t -> startVoiceCommand()
            else -> { /* Sin coincidencia: no inventar acción */ }
        }
    }
}
