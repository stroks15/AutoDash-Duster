package com.stroks.autodash

import androidx.car.app.CarAppService
import androidx.car.app.Session
import androidx.car.app.validation.HostValidator

/**
 * Punto de entrada de Android Auto.
 *
 * El host del auto (el estéreo) se conecta a este servicio, que vive
 * en el TELÉFONO. Todo lo que se ve en la pantalla de 8" lo dibuja
 * este proceso; el estéreo solo muestra templates + el Surface que
 * le enviamos. Por eso no es un "escritorio virtual independiente":
 * si el teléfono se apaga, la proyección se apaga con él.
 */
class AutoDashService : CarAppService() {

    override fun onCreateSession(): Session = AutoDashSession()

    override fun createHostValidator(): HostValidator {
        // ALLOW_ALL: imprescindible para probar por sideload / UnknownAuto.
        // Para publicar en Play, Google exige validar solo hosts conocidos;
        // cambiar esto NO hace que la app aparezca en Play por sí solo.
        return HostValidator.ALLOW_ALL_HOSTS_VALIDATOR
    }
}
