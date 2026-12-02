package com.stroks.autodash.apps

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri

/**
 * Lanzador de apps del teléfono: YouTube, TikTok, Facebook, ReelShort.
 *
 * LÉELO ANTES DE PROBARLO — esto es lo que SÍ hace y lo que NO:
 *
 * SÍ hace (en el TELÉFONO):
 *  - Detecta si la app está instalada (requiere <queries> en el Manifest,
 *    ya añadido; sin eso Android 11+ devuelve siempre "no instalada").
 *  - La abre con su intent de lanzamiento normal.
 *  - Si no está instalada, abre su ficha en Google Play.
 *
 * NO hace (y ninguna app de Car App Library puede hacerlo):
 *  - NO reproduce YouTube / TikTok / Facebook / ReelShort DENTRO de la
 *    pantalla del auto. Google solo permite en Android Auto las
 *    categorías aprobadas (navegación, medios de audio, mensajería...).
 *    El video está bloqueado por diseño, y más en movimiento.
 *  - NO las abre "sin que se abran en el celular". Son apps del teléfono:
 *    se ejecutan en el teléfono. Al lanzarlas desde el auto, el host
 *    las abre en el teléfono (y enciende su pantalla). No hay forma
 *    oficial de proyectar su interfaz en el estéreo.
 *  - NO siguen funcionando "con el celular bloqueado" como si fueran
 *    independientes: si el teléfono se apaga o se mata el proceso,
 *    se corta todo, igual que con el tablero. Con la pantalla apagada
 *    pero el teléfono encendido, Android Auto sigue; el video, no.
 *
 * Alternativa real (fuera de esta app, no oficial, úsala bajo tu
 * responsabilidad y solo con el auto detenido): apps de mirroring
 * como Fermata Auto / CarStream instaladas por AAAD, que duplican la
 * pantalla del teléfono en el auto. Google las bloquea cada cierto
 * tiempo, no pasan Play y no es lo que hace AutoDash. No se incluye
 * ese código aquí para no venderte una función que se rompería.
 */
enum class LaunchResult { LAUNCHED, NOT_INSTALLED_OPENED_STORE, FAILED }

data class PhoneApp(
    val id: String,
    val name: String,
    /** Paquete verificado en Google Play. ReelShort es
     *  com.newleaf.app.android.victor (su ficha de Play lo muestra así),
     *  NO com.newleafpublishing.reelshort. */
    val packageName: String,
    val webFallback: String,
)

object PhoneAppsLauncher {

    val APPS = listOf(
        PhoneApp("youtube", "YouTube", "com.google.android.youtube", "https://www.youtube.com"),
        PhoneApp("tiktok", "TikTok", "com.zhiliaoapp.musically", "https://www.tiktok.com"),
        PhoneApp("facebook", "Facebook", "com.facebook.katana", "https://www.facebook.com"),
        PhoneApp("reelshort", "ReelShort", "com.newleaf.app.android.victor", "https://www.reelshort.com"),
    )

    fun isInstalled(context: Context, app: PhoneApp): Boolean {
        return try {
            context.packageManager.getPackageInfo(app.packageName, 0)
            true
        } catch (_: PackageManager.NameNotFoundException) {
            false
        }
    }

    /**
     * Abre la app en el TELÉFONO. Llamarlo desde CarContext intentará
     * lo mismo, pero el host de Android Auto puede rechazarlo o abrirlo
     * en el teléfono: ese es el comportamiento real, no un bug.
     */
    fun launch(context: Context, app: PhoneApp): LaunchResult {
        return try {
            val pm = context.packageManager
            val intent = pm.getLaunchIntentForPackage(app.packageName)
            if (intent != null) {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(intent)
                LaunchResult.LAUNCHED
            } else {
                // No instalada: Play Store, y si no hay Play, la web.
                val store = Intent(
                    Intent.ACTION_VIEW,
                    Uri.parse("market://details?id=${app.packageName}")
                ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
                try {
                    context.startActivity(store)
                } catch (_: Exception) {
                    context.startActivity(
                        Intent(Intent.ACTION_VIEW, Uri.parse(app.webFallback)).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                    )
                }
                LaunchResult.NOT_INSTALLED_OPENED_STORE
            }
        } catch (_: Exception) {
            LaunchResult.FAILED
        }
    }

    fun launchById(context: Context, id: String): LaunchResult {
        val app = APPS.firstOrNull { it.id == id } ?: return LaunchResult.FAILED
        return launch(context, app)
    }
}
