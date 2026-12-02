package com.stroks.autodash.apps

import androidx.car.app.CarContext
import androidx.car.app.Screen
import androidx.car.app.model.CarText
import androidx.car.app.model.GridItem
import androidx.car.app.model.GridTemplate
import androidx.car.app.model.Template

/**
 * Pantalla "Apps" dentro de Android Auto.
 *
 * Es un GridTemplate: la única forma en Car App Library de mostrar
 * una lista de apps con toque. Cada tarjeta dice explícitamente
 * "Se abre en el teléfono", para no prometer video en el auto.
 *
 * Al tocarla, PhoneAppsLauncher intenta abrir la app. Comportamiento
 * real en el auto: el host puede (a) abrirla en el teléfono y
 * encender su pantalla, o (b) rechazar el intent por no ser una
 * acción permitida en el auto. Ninguna de las dos es video en el
 * estéreo, y eso está documentado en PhoneAppsLauncher.kt y README.
 */
class VideoAppsScreen(carContext: CarContext) : Screen(carContext) {

    override fun onGetTemplate(): Template {
        val builder = GridTemplate.Builder()
            .setTitle("Apps del teléfono")

        for (app in PhoneAppsLauncher.APPS) {
            val installed = PhoneAppsLauncher.isInstalled(carContext, app)
            builder.addGridItem(
                GridItem.Builder()
                    .setTitle(CarText.create(app.name))
                    .setText(
                        CarText.create(
                            if (installed) "Instalada — se abre en el teléfono"
                            else "No instalada — abre Play Store"
                        )
                    )
                    .setOnClickListener {
                        PhoneAppsLauncher.launch(carContext, app)
                        invalidate()
                    }
                    .build()
            )
        }

        // Aviso honesto dentro de la propia pantalla del auto.
        builder.addGridItem(
            GridItem.Builder()
                .setTitle(CarText.create("Video en el auto"))
                .setText(CarText.create("Android Auto bloquea el video. Estas apps se abren en el teléfono."))
                .build()
        )

        return builder.build()
    }
}
