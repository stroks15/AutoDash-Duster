package com.stroks.autodash

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.view.Surface
import androidx.appcompat.content.res.AppCompatResources
import androidx.car.app.CarContext
import androidx.car.app.SurfaceCallback
import androidx.car.app.SurfaceContainer
import com.stroks.autodash.location.LocationProvider
import com.stroks.autodash.media.SpotifyWidgetController
import com.stroks.autodash.voice.VoiceAssistantWidget
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.sin

/**
 * Dibuja TODO el tablero sobre el Surface del auto con Canvas.
 *
 * Es la única forma de lograr el diseño pedido (reloj grande, Duster
 * animada, Spotify, voz) dentro de Android Auto: el template solo da
 * el marco; el dibujo libre vive en este Surface.
 *
 * Animación:
 *  - 0 km/h: "respiración" de suspensión (sin/cos), LED encendidos.
 *  - > 1 km/h: líneas de asfalto en movimiento, ruedas girando
 *    (rueda dibujada por el drawable; la rotación se simula con el
 *    desplazamiento del suelo + inclinación), inclinación por aceleración.
 *  - Velocímetro digital en tiempo real desde FusedLocationProvider.
 *
 * Hilo de dibujo: un Job con delay(33ms) ~30fps. Se detiene cuando
 * el Surface se destruye o la sesión muere. No usar Choreographer
 * aquí: el Surface del host no es una View.
 */
class DusterDashboardRenderer(
    private val carContext: CarContext,
    private val locationProvider: LocationProvider,
    private val spotify: SpotifyWidgetController,
    private val voice: VoiceAssistantWidget,
) : SurfaceCallback {

    private var surface: Surface? = null
    private var visibleArea: Rect = Rect()
    private var drawJob: Job? = null
    private val scope = CoroutineScope(Dispatchers.Default)

    private var speedKmh: Float = 0f
    private var roadOffset: Float = 0f
    private var frame: Long = 0
    private var lastSpeed: Float = 0f
    private var tiltDegrees: Float = 0f

    private var spotifyTitle: String = ""
    private var spotifyArtist: String = ""
    private var spotifyPlaying: Boolean = false
    private var voiceListening: Boolean = false
    private var voiceLevel: Float = 0f

    private val dusterDrawable: Drawable? =
        AppCompatResources.getDrawable(carContext, R.drawable.duster_2025_red)

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    // ---------- SurfaceCallback (API oficial, ver developer.android.com) ----------

    override fun onSurfaceAvailable(surfaceContainer: SurfaceContainer) {
        surface = surfaceContainer.surface
        startLoop()
    }

    override fun onSurfaceDestroyed(surfaceContainer: SurfaceContainer) {
        stopLoop()
        surface = null
    }

    override fun onVisibleAreaChanged(visibleArea: Rect) {
        this.visibleArea = Rect(visibleArea)
    }

    override fun onStableAreaChanged(stableArea: Rect) { /* reservado */ }

    fun stop() = stopLoop()

    private fun startLoop() {
        if (drawJob?.isActive == true) return
        drawJob = scope.launch {
            // Observa velocidad + Spotify + voz en un solo combine.
            launch {
                combine(
                    locationProvider.speedKmh,
                    spotify.state,
                    voice.state
                ) { speed, sp, vs -> Triple(speed, sp, vs) }
                    .collect { (speed, sp, vs) ->
                        speedKmh = speed
                        spotifyTitle = sp.title
                        spotifyArtist = sp.artist
                        spotifyPlaying = sp.isPlaying
                        voiceListening = vs.listening
                        voiceLevel = vs.level
                    }
            }
            while (true) {
                drawFrame()
                delay(33L)
            }
        }
    }

    private fun stopLoop() {
        drawJob?.cancel()
        drawJob = null
    }

    // ---------- Dibujo ----------

    private fun drawFrame() {
        val surf = surface ?: return
        val width = if (visibleArea.width() > 0) visibleArea.width() else 1280
        val height = if (visibleArea.height() > 0) visibleArea.height() else 720
        frame++

        // Aceleración (para la inclinación): diferencia de velocidad.
        val accel = (speedKmh - lastSpeed).coerceIn(-8f, 8f)
        lastSpeed = speedKmh
        tiltDegrees = (tiltDegrees * 0.9f + (accel * 0.35f)).coerceIn(-3f, 3f)

        val moving = speedKmh > 1f
        if (moving) roadOffset = (roadOffset + speedKmh * 0.35f) % 120f

        // "Respiración" a 0 km/h: seno lento, amplitud pequeña.
        val breathe = if (moving) 0f else sin(frame * 0.04).toFloat() * 4f

        var canvas: Canvas? = null
        try {
            canvas = surf.lockCanvas(null) ?: return
            drawDashboard(canvas, width, height, breathe, moving)
        } catch (_: Exception) {
            // Surface destruido entre medias: el próximo frame lo retoma.
        } finally {
            try { if (canvas != null) surf.unlockCanvasAndPost(canvas) } catch (_: Exception) { }
        }
    }

    private fun drawDashboard(c: Canvas, w: Int, h: Int, breathe: Float, moving: Boolean) {
        // Fondo oscuro
        paint.style = Paint.Style.FILL
        paint.color = Color.parseColor("#0B0F1A")
        c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), paint)

        // --- Columna izquierda: reloj, fecha, velocidad, batería ---
        val timeFmt = SimpleDateFormat("HH:mm", Locale.getDefault())
        val dateFmt = SimpleDateFormat("EEE d MMM", Locale("es", "MX"))
        val now = Date()
        paint.color = Color.WHITE
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        paint.textSize = h * 0.14f
        paint.textAlign = Paint.Align.LEFT
        c.drawText(timeFmt.format(now), w * 0.03f, h * 0.20f, paint)

        paint.typeface = Typeface.DEFAULT
        paint.textSize = h * 0.045f
        paint.color = Color.parseColor("#9AA7C2")
        c.drawText(dateFmt.format(now), w * 0.03f, h * 0.27f, paint)
        // Clima: placeholder. Conectar OpenWeather requiere API key;
        // no inventar datos: se muestra "—" hasta conectar el servicio.
        c.drawText("Clima  —°  ·  Conecta tu API de clima", w * 0.03f, h * 0.34f, paint)

        // Velocímetro circular
        val cx = w * 0.13f
        val cy = h * 0.68f
        val r = h * 0.20f
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = h * 0.025f
        paint.color = Color.parseColor("#1E2A45")
        c.drawCircle(cx, cy, r, paint)
        paint.color = Color.parseColor("#FF3B30")
        paint.strokeCap = Paint.Cap.ROUND
        val sweep = (speedKmh / 180f * 270f).coerceIn(0f, 270f)
        c.drawArc(cx - r, cy - r, cx + r, cy + r, 135f, sweep, false, paint)
        paint.style = Paint.Style.FILL
        paint.color = Color.WHITE
        paint.textAlign = Paint.Align.CENTER
        paint.textSize = h * 0.11f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        c.drawText("${speedKmh.toInt()}", cx, cy + h * 0.03f, paint)
        paint.textSize = h * 0.04f
        paint.color = Color.parseColor("#9AA7C2")
        paint.typeface = Typeface.DEFAULT
        c.drawText("km/h", cx, cy + h * 0.09f, paint)
        // Batería del teléfono (placeholder honesto: sin BatteryManager
        // en CarContext no se inventa un %; se lee en MainActivity).
        c.drawText("Batería del teléfono: ver en el teléfono", w * 0.03f, h * 0.94f, paint)

        // --- Centro: saludo + Duster + Spotify ---
        paint.textAlign = Paint.Align.CENTER
        paint.color = Color.WHITE
        paint.textSize = h * 0.075f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        c.drawText(carContext.getString(R.string.greeting), w * 0.50f, h * 0.14f, paint)

        // Suelo / asfalto
        val groundY = h * 0.72f
        paint.color = Color.parseColor("#141B2E")
        c.drawRect(w * 0.28f, groundY, w * 0.72f, h * 0.78f, paint)
        // Líneas de carril en movimiento
        paint.color = Color.parseColor("#FFB020")
        paint.strokeWidth = h * 0.012f
        var x = w * 0.28f + (roadOffset / 120f) * w * 0.06f
        while (x < w * 0.72f) {
            c.drawLine(x, groundY + h * 0.03f, x + w * 0.03f, groundY + h * 0.03f, paint)
            x += w * 0.06f
        }

        // Duster con inclinación + respiración
        dusterDrawable?.let { d ->
            val dw = (w * 0.38f).toInt()
            // Proporción real del drawable (el PNG es 1839x848, no 480x180):
            // así no se deforma la Duster al cambiar de vector a foto.
            val dh = if (d.intrinsicWidth > 0 && d.intrinsicHeight > 0)
                (dw * d.intrinsicHeight / d.intrinsicWidth) else (dw * 180 / 480)
            val left = (w * 0.50f - dw / 2).toInt()
            val top = (groundY - dh + breathe).toInt()
            c.save()
            c.rotate(tiltDegrees, w * 0.50f, groundY)
            d.setBounds(left, top, left + dw, top + dh)
            d.draw(c)
            c.restore()
            // LED: brillo sutil cuando está detenido
            if (!moving) {
                paint.color = Color.argb(60, 255, 233, 168)
                c.drawCircle(w * 0.68f, top + dh * 0.45f, h * 0.03f, paint)
            }
        }

        // Spotify debajo del auto
        paint.textAlign = Paint.Align.CENTER
        paint.color = Color.WHITE
        paint.textSize = h * 0.05f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        val track = if (spotifyTitle.isBlank()) "Spotify — sin reproducción" else spotifyTitle
        c.drawText(track, w * 0.50f, h * 0.86f, paint)
        paint.typeface = Typeface.DEFAULT
        paint.textSize = h * 0.04f
        paint.color = Color.parseColor("#9AA7C2")
        val sub = if (spotifyArtist.isBlank()) "Toca Spotify en el teléfono para empezar"
                   else "${if (spotifyPlaying) "▶ " else "⏸ "}$spotifyArtist"
        c.drawText(sub, w * 0.50f, h * 0.92f, paint)

        // --- Derecha: "Camino a casa" + asistente de voz ---
        paint.textAlign = Paint.Align.LEFT
        paint.color = Color.parseColor("#141B2E")
        c.drawRoundRect(w * 0.76f, h * 0.12f, w * 0.97f, h * 0.32f, h * 0.03f, h * 0.03f, paint)
        paint.color = Color.WHITE
        paint.textSize = h * 0.05f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        c.drawText("Camino a casa", w * 0.78f, h * 0.20f, paint)
        paint.typeface = Typeface.DEFAULT
        paint.textSize = h * 0.04f
        paint.color = Color.parseColor("#9AA7C2")
        c.drawText("Toca el botón Casa arriba", w * 0.78f, h * 0.27f, paint)

        // Asistente: círculo + ondas
        val vx = w * 0.865f
        val vy = h * 0.58f
        val vr = h * 0.11f
        paint.color = if (voiceListening) Color.parseColor("#FF3B30") else Color.parseColor("#1E2A45")
        paint.style = Paint.Style.FILL
        c.drawCircle(vx, vy, vr, paint)
        // Ondas: 3 arcos cuya amplitud sigue voiceLevel
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = h * 0.01f
        paint.color = Color.WHITE
        for (i in 1..3) {
            val rr = vr + i * h * 0.03f + voiceLevel * h * 0.04f * i
            paint.alpha = (200 - i * 50).coerceIn(0, 255)
            c.drawCircle(vx, vy, rr, paint)
        }
        paint.alpha = 255
        paint.style = Paint.Style.FILL
        paint.textAlign = Paint.Align.CENTER
        paint.textSize = h * 0.06f
        c.drawText("🎙", vx, vy + h * 0.02f, paint)
        paint.textSize = h * 0.04f
        paint.color = Color.parseColor("#9AA7C2")
        c.drawText(if (voiceListening) "Escuchando…" else "Toca Voz para hablar", vx, vy + h * 0.20f, paint)

        // Dock inferior (dibujado, no táctil por zonas: los toques reales
        // son las acciones del NavigationTemplate; ver DashboardScreen).
        paint.color = Color.parseColor("#9AA7C2")
        paint.textSize = h * 0.035f
        paint.textAlign = Paint.Align.CENTER
        c.drawText("Maps  •  Spotify  •  Teléfono  •  Voz   —  usa los botones del auto", w * 0.50f, h * 0.985f, paint)
    }
}
