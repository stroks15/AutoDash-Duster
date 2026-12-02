package com.stroks.autodash

import android.content.Intent
import android.net.Uri
import androidx.car.app.CarContext
import androidx.car.app.Screen
import androidx.car.app.ScreenManager
import androidx.car.app.model.Action
import androidx.car.app.model.ActionStrip
import androidx.car.app.model.Template
import androidx.car.app.navigation.NavigationTemplate
import com.stroks.autodash.apps.VideoAppsScreen
import com.stroks.autodash.location.LocationProvider
import com.stroks.autodash.media.SpotifyWidgetController
import com.stroks.autodash.voice.VoiceAssistantWidget

/**
 * La ÚNICA pantalla del tablero.
 *
 * Límite real de Car App Library que el prompt original no decía:
 * NO se puede dibujar un launcher libre con widgets, dock y tarjetas
 * como en el teléfono. Solo existen templates. Por eso el diseño es:
 *  - NavigationTemplate: el único con Surface para animar la Duster.
 *    En ese Surface, DusterDashboardRenderer dibuja reloj, velocidad,
 *    saludo, Duster, Spotify y asistente (todo en Canvas).
 *  - ActionStrip: los botones grandes que SÍ son táctiles nativos
 *    del auto: Casa, Spotify, Voz. El host decide su posición exacta
 *    y puede limitar su número.
 *
 * Los botones de la barra inferior del diseño original NO existen
 * como dock libre en Android Auto; aquí son acciones del template.
 */
class DashboardScreen(
    carContext: CarContext,
    private val renderer: DusterDashboardRenderer,
    private val spotify: SpotifyWidgetController,
    private val voice: VoiceAssistantWidget,
    private val locationProvider: LocationProvider,
) : Screen(carContext) {

    fun handleIntent(intent: Intent) {
        if (Intent.ACTION_VOICE_COMMAND == intent.action) {
            voice.startVoiceCommand()
        }
        invalidate()
    }

    override fun onGetTemplate(): Template {
        val navBuilder = NavigationTemplate.Builder()
            .setActionStrip(
                ActionStrip.Builder()
                    .addAction(
                        Action.Builder()
                            .setTitle(carContext.getString(R.string.home_shortcut))
                            .setOnClickListener { openMapsHome() }
                            .build()
                    )
                    .addAction(
                        Action.Builder()
                            .setTitle("Spotify")
                            .setOnClickListener { spotify.togglePlayPause() }
                            .build()
                    )
                    .addAction(
                        Action.Builder()
                            .setTitle("Voz")
                            .setOnClickListener { voice.startVoiceCommand() }
                            .build()
                    )
                    .addAction(
                        Action.Builder()
                            .setTitle("Apps")
                            .setOnClickListener { openVideoApps() }
                            .build()
                    )
                    .build()
            )

        // Vía oficial (docs de NavigationTemplate): el template no expone
        // el lienzo; se dibuja con setSurfaceCallback. Si el host no lo
        // entrega, el renderer simplemente no recibe Surface (sin crash).
        try {
            navBuilder.setSurfaceCallback(renderer)
        } catch (_: Exception) {
            // Host antiguo: seguir con template sin animación.
        }

        return navBuilder.build()
    }

    private fun openVideoApps() {
        // Abre la pantalla GridTemplate con YouTube / TikTok /
        // Facebook / ReelShort. Ojo: tocar ahí abre la app EN EL
        // TELÉFONO (o Play si no está instalada). No es video en el auto.
        try {
            carContext.getCarService(ScreenManager::class.java)
                .push(VideoAppsScreen(carContext))
        } catch (_: Exception) {
            // Host sin ScreenManager: no se puede navegar, sin crash.
        }
    }

    private fun openMapsHome() {
        // Navegación real: delega en Maps instalado en el teléfono.
        // Android Auto NO permite incrustar un mapa propio aquí sin ser
        // app de navegación certificada; se abre la app de navegación.
        val uri = Uri.parse("google.navigation:q=Casa")
        val intent = Intent(Intent.ACTION_VIEW, uri).apply {
            setPackage("com.google.android.apps.maps")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            carContext.startActivity(intent)
        } catch (_: Exception) {
            carContext.startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=Casa")).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            )
        }
    }

    override fun onResume() {
        super.onResume()
        invalidate()
    }
}
