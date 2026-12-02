package com.stroks.autodash.location

import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.os.Build
import android.os.IBinder
import android.os.Looper
import androidx.car.app.CarContext
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.stroks.autodash.R
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Velocidad real por GPS (FusedLocationProviderClient).
 * - speedKmh: location.speed (m/s) * 3.6. Si el GPS no da speed,
 *   se calcula por distancia/tiempo entre fixes (respaldo simple).
 * - Requiere ACCESS_FINE_LOCATION concedido en el teléfono.
 *   Sin permiso, speedKmh queda en 0 y el tablero muestra 0 km/h
 *   (no se inventa velocidad).
 */
class LocationProvider(private val carContext: CarContext) {

    private val _speedKmh = MutableStateFlow(0f)
    val speedKmh: StateFlow<Float> = _speedKmh

    private val fused: FusedLocationProviderClient =
        LocationServices.getFusedLocationProviderClient(carContext)

    private var lastLocation: Location? = null
    private var lastTimeMs: Long = 0L

    private val callback = object : LocationCallback() {
        override fun onLocationResult(result: LocationResult) {
            val loc = result.lastLocation ?: return
            val now = System.currentTimeMillis()
            val kmh = if (loc.hasSpeed()) {
                loc.speed * 3.6f
            } else {
                val prev = lastLocation
                if (prev != null && lastTimeMs > 0) {
                    val dt = (now - lastTimeMs) / 1000f
                    if (dt > 0) (loc.distanceTo(prev) / dt * 3.6f) else 0f
                } else 0f
            }
            // Filtro: ignora saltos imposibles (> 250 km/h en un fix).
            if (kmh in 0f..250f) _speedKmh.value = kmh
            lastLocation = loc
            lastTimeMs = now
        }
    }

    @SuppressLint("MissingPermission")
    fun start() {
        if (ActivityCompat.checkSelfPermission(carContext, Manifest.permission.ACCESS_FINE_LOCATION)
            != PackageManager.PERMISSION_GRANTED
        ) return // Sin permiso no se arranca; el usuario lo concede en el teléfono.
        val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 1000L)
            .setMinUpdateIntervalMillis(500L)
            .build()
        fused.requestLocationUpdates(request, callback, Looper.getMainLooper())
    }

    fun stop() {
        try { fused.removeLocationUpdates(callback) } catch (_: Exception) { }
    }
}

/**
 * Foreground service que mantiene el GPS vivo con la pantalla apagada.
 * Es un servicio normal de Android, no requiere Shizuku.
 */
class LocationForegroundService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val channelId = "autodash_location"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val ch = NotificationChannel(channelId, "AutoDash ubicación", NotificationManager.IMPORTANCE_LOW)
            getSystemService(NotificationManager::class.java)?.createNotificationChannel(ch)
        }
        val notification: Notification = NotificationCompat.Builder(this, channelId)
            .setContentTitle("AutoDash Duster activo")
            .setContentText("Tablero en el auto — GPS activo")
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setOngoing(true)
            .build()
        startForeground(1, notification)
        return START_STICKY
    }
}
