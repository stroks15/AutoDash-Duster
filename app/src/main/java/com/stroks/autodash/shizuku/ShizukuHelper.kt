package com.stroks.autodash.shizuku

import android.content.Context
import android.content.pm.PackageManager
import rikka.shizuku.Shizuku

/**
 * Shizuku — OPCIONAL y NO necesario para Android Auto.
 *
 * Qué SÍ puede hacer (si el usuario lo instala y concede):
 *  - Comprobar si Shizuku está corriendo y si la app tiene permiso.
 *  - Pedir permisos de sistema vía Shizuku (p. ej. WRITE_SECURE_SETTINGS).
 *
 * Qué NO puede hacer (y el prompt original lo daba por hecho):
 *  - Mantener "el wakelock de CPU y GPS activos con la pantalla apagada"
 *    como algo distinto al foreground service normal: eso ya lo hace
 *    LocationForegroundService con WAKE_LOCK + foregroundServiceType.
 *  - Hacer que la app sea independiente del teléfono ni instalar nada
 *    en el estéreo de agencia (que no es Android).
 *
 * Por eso esta clase solo expone comprobación + solicitud de permiso.
 * Si no usas Shizuku, borra este archivo y las 2 dependencias en
 * app/build.gradle.kts; nada más depende de él.
 */
object ShizukuHelper {

    fun isAvailable(context: Context): Boolean {
        return try {
            Shizuku.pingBinder()
        } catch (_: Exception) {
            false
        }
    }

    fun hasPermission(): Boolean {
        return try {
            Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        } catch (_: Exception) {
            false
        }
    }

    fun requestPermission(code: Int) {
        try {
            Shizuku.requestPermission(code)
        } catch (_: Exception) {
            // Shizuku no instalado / no corriendo: ignorar, la app sigue.
        }
    }

    fun addListener(listener: Shizuku.OnRequestPermissionResultListener) {
        try { Shizuku.addRequestPermissionResultListener(listener) } catch (_: Exception) { }
    }

    fun removeListener(listener: Shizuku.OnRequestPermissionResultListener) {
        try { Shizuku.removeRequestPermissionResultListener(listener) } catch (_: Exception) { }
    }
}
