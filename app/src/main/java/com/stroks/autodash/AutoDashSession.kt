package com.stroks.autodash

import android.content.Intent
import androidx.car.app.Screen
import androidx.car.app.Session
import com.stroks.autodash.location.LocationForegroundService
import com.stroks.autodash.location.LocationProvider
import com.stroks.autodash.media.SpotifyWidgetController
import com.stroks.autodash.voice.VoiceAssistantWidget

/**
 * Una sesión = una conexión con el auto.
 * Aquí viven los controladores compartidos por la pantalla y el renderer.
 * Cuando el auto se desconecta, onDestroy limpia GPS y Spotify.
 */
class AutoDashSession : Session() {

    lateinit var locationProvider: LocationProvider
        private set
    lateinit var spotify: SpotifyWidgetController
        private set
    lateinit var voice: VoiceAssistantWidget
        private set
    lateinit var renderer: DusterDashboardRenderer
        private set

    private var dashboardScreen: DashboardScreen? = null

    override fun onCreateScreen(intent: Intent): Screen {
        locationProvider = LocationProvider(carContext)
        spotify = SpotifyWidgetController(carContext)
        voice = VoiceAssistantWidget(carContext)
        renderer = DusterDashboardRenderer(carContext, locationProvider, spotify, voice)

        // Mantiene el GPS vivo con la pantalla del teléfono apagada.
        // No es magia de Shizuku: es un foreground service normal.
        carContext.startForegroundService(
            Intent(carContext, LocationForegroundService::class.java)
        )
        locationProvider.start()
        spotify.start()

        return DashboardScreen(carContext, renderer, spotify, voice, locationProvider)
            .also { dashboardScreen = it }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        dashboardScreen?.handleIntent(intent)
    }

    override fun onDestroy() {
        try { locationProvider.stop() } catch (_: Exception) { }
        try { spotify.stop() } catch (_: Exception) { }
        try { renderer.stop() } catch (_: Exception) { }
        dashboardScreen = null
        super.onDestroy()
    }
}
