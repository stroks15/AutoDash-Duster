package com.stroks.autodash.media

import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.car.app.CarContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

data class SpotifyState(
    val title: String = "",
    val artist: String = "",
    val isPlaying: Boolean = false,
    val hasSession: Boolean = false,
)

/**
 * Control de Spotify por MediaSession — la vía oficial.
 *
 * NO abre la app de Spotify en el teléfono ni depende de raspar
 * notificaciones para play/pause/siguiente/anterior. Busca la sesión
 * activa de Spotify (paquete com.spotify.music) y le manda comandos
 * con MediaController.getTransportControls().
 *
 * La carátula (Bitmap) sí llega por MediaMetadata.METADATA_KEY_ALBUM_ART
 * cuando Spotify la expone; en el Surface del auto este controlador
 * solo expone título/artista/estado (el dibujo de la carátula en
 * Canvas queda como TODO: decodificar el Bitmap en el renderer).
 * Si no hay sesión activa, el widget muestra "sin reproducción".
 */
class SpotifyWidgetController(private val carContext: CarContext) {

    private val _state = MutableStateFlow(SpotifyState())
    val state: StateFlow<SpotifyState> = _state

    private val sessionManager =
        carContext.getSystemService(Context.MEDIA_SESSION_SERVICE) as MediaSessionManager

    private val controllerCallback = object : MediaController.Callback() {
        override fun onPlaybackStateChanged(state: PlaybackState?) { refresh() }
        override fun onMetadataChanged(metadata: MediaMetadata?) { refresh() }
        override fun onSessionDestroyed() { refresh() }
    }

    private val activeSessionsListener =
        MediaSessionManager.OnActiveSessionsChangedListener { refresh() }

    private var controller: MediaController? = null

    fun start() {
        try {
            sessionManager.addOnActiveSessionsChangedListener(
                activeSessionsListener,
                ComponentName(carContext, SpotifyNotificationListener::class.java)
            )
        } catch (_: Exception) { /* Sin permiso de listener, seguir con polling en refresh() */ }
        refresh()
    }

    fun stop() {
        try { sessionManager.removeOnActiveSessionsChangedListener(activeSessionsListener) } catch (_: Exception) { }
        try { controller?.unregisterCallback(controllerCallback) } catch (_: Exception) { }
        controller = null
    }

    fun refresh() {
        val sessions = try {
            sessionManager.getActiveSessions(
                ComponentName(carContext, SpotifyNotificationListener::class.java)
            )
        } catch (_: Exception) { emptyList() }

        val spotify = sessions.firstOrNull { it.packageName == "com.spotify.music" }
            ?: sessions.firstOrNull() // respaldo: cualquier reproductor activo

        if (spotify == null) {
            _state.value = SpotifyState()
            return
        }
        if (controller !== spotify) {
            try { controller?.unregisterCallback(controllerCallback) } catch (_: Exception) { }
            controller = spotify
            try { spotify.registerCallback(controllerCallback) } catch (_: Exception) { }
        }
        val md = spotify.metadata
        val playing = spotify.playbackState?.state == PlaybackState.STATE_PLAYING
        _state.value = SpotifyState(
            title = md?.getString(MediaMetadata.METADATA_KEY_TITLE).orEmpty(),
            artist = md?.getString(MediaMetadata.METADATA_KEY_ARTIST).orEmpty(),
            isPlaying = playing,
            hasSession = true,
        )
    }

    fun albumArt(): Bitmap? {
        val md = controller?.metadata ?: return null
        return md.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: md.getBitmap(MediaMetadata.METADATA_KEY_ART)
    }

    fun togglePlayPause() {
        val c = controller ?: run { refresh(); return }
        if (c.playbackState?.state == PlaybackState.STATE_PLAYING) c.transportControls.pause()
        else c.transportControls.play()
        refresh()
    }

    fun next() { controller?.transportControls?.skipToNext(); refresh() }
    fun previous() { controller?.transportControls?.skipToPrevious(); refresh() }
}

/**
 * Respaldo para carátula / detección cuando MediaSession no expone
 * la sesión (algunas versiones de Spotify). Requiere que el usuario
 * conceda "Acceso a notificaciones" a AutoDash. No controla nada:
 * solo observa. Si no se concede, la app funciona igual sin este extra.
 */
class SpotifyNotificationListener : NotificationListenerService() {
    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn?.packageName != "com.spotify.music") return
        // Aquí se podría extraer la carátula del Notification.extras.
        // Se deja como punto de extensión: el control ya lo hace
        // SpotifyWidgetController por MediaSession.
    }
    override fun onNotificationRemoved(sbn: StatusBarNotification?) { }
}
