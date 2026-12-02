package com.stroks.autodash.phone

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import com.stroks.autodash.R
import com.stroks.autodash.apps.LaunchResult
import com.stroks.autodash.apps.PhoneAppsLauncher
import com.stroks.autodash.shizuku.ShizukuHelper

/**
 * Pantalla del TELÉFONO: ayuda, permisos y lanzador de apps.
 *
 * El tablero NO se muestra aquí: se proyecta en el auto.
 * Los botones de YouTube / TikTok / Facebook / ReelShort de abajo
 * SÍ funcionan aquí, en el teléfono, porque son apps del teléfono.
 * En el auto, la pantalla "Apps" hace lo mismo, pero el video no se
 * proyecta en el estéreo: se abre en el teléfono.
 */
class MainActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 48, 48, 48)
        }
        val title = TextView(this).apply {
            text = getString(R.string.phone_help_title)
            textSize = 24f
        }
        val body = TextView(this).apply {
            text = getString(R.string.phone_help_body)
            textSize = 16f
        }
        val shizuku = TextView(this).apply {
            text = if (ShizukuHelper.isAvailable(this@MainActivity))
                "Shizuku: disponible (opcional)"
            else
                "Shizuku: no instalado (opcional, no necesario)"
            textSize = 14f
        }
        layout.addView(title)
        layout.addView(body)
        layout.addView(shizuku)

        val appsTitle = TextView(this).apply {
            text = "Apps del teléfono (se abren aquí, en el teléfono):"
            textSize = 16f
        }
        layout.addView(appsTitle)
        for (app in PhoneAppsLauncher.APPS) {
            val installed = PhoneAppsLauncher.isInstalled(this, app)
            val button = Button(this).apply {
                text = if (installed) "Abrir ${app.name}" else "Instalar ${app.name} (Play)"
                setOnClickListener {
                    when (PhoneAppsLauncher.launch(this@MainActivity, app)) {
                        LaunchResult.LAUNCHED -> { /* abierta */ }
                        LaunchResult.NOT_INSTALLED_OPENED_STORE ->
                            Toast.makeText(this@MainActivity, "${app.name} no instalada, abriendo Play Store", Toast.LENGTH_SHORT).show()
                        LaunchResult.FAILED ->
                            Toast.makeText(this@MainActivity, "No se pudo abrir ${app.name}", Toast.LENGTH_SHORT).show()
                    }
                }
            }
            layout.addView(button)
        }
        setContentView(layout)

        // Pide ubicación fina para la velocidad. Sin ella, el tablero
        // marca 0 km/h. El acceso a notificaciones de Spotify se concede
        // a mano en Ajustes (no se puede pedir por diálogo normal).
        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
            != PackageManager.PERMISSION_GRANTED
        ) {
            ActivityCompat.requestPermissions(
                this,
                arrayOf(Manifest.permission.ACCESS_FINE_LOCATION),
                1001
            )
        }
    }
}
