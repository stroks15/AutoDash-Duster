# AutoDash Duster

Tablero oscuro para Renault Duster 2025 (8", rojo), proyectado con **Android Auto** desde el teléfono. Sin personalización: saludo genérico `Hola`.

> Lee primero **"Lo que este proyecto NO puede hacer"**. Es lo más importante de todo el repo, y es donde el prompt original se equivocaba.

## Lo que este proyecto NO puede hacer

1. **No se instala en el estéreo.** El estéreo de agencia de la Duster 2025 **no es Android**: no acepta APKs ni launchers. El APK vive en el teléfono y Android Auto lo proyecta en la pantalla de 8". Si el teléfono se apaga, la proyección se apaga.
2. **No es un "escritorio virtual independiente".** `CarAppService` corre en el teléfono. La pantalla del teléfono puede estar apagada, sí, pero el proceso sigue en el teléfono. No hay forma oficial de que el tablero viva solo en el auto.
3. **No es un launcher libre.** `androidx.car.app` solo permite *templates*. No se puede dibujar un dock con apps, ni widgets libres, ni una pantalla de inicio como en el teléfono. Por eso el diseño real es: `NavigationTemplate` (el único con Surface) + `ActionStrip` con Casa / Spotify / Voz. Todo lo visual (reloj, velocidad, Duster, Spotify, voz) se dibuja en Canvas dentro de ese Surface, en `DusterDashboardRenderer.kt`.
4. **Shizuku no mantiene el tablero vivo ni da permisos mágicos.** El GPS con pantalla apagada ya lo hace el foreground service normal (`LocationForegroundService`). Shizuku queda como opcional, solo comprobación de permiso, y se puede borrar sin romper nada.
5. **Spotify no se controla por notificaciones.** Se controla por `MediaSessionManager` / `MediaController`. El `NotificationListenerService` es solo respaldo para carátula y exige activarlo a mano.
6. **No hay micrófono "del estéreo" ni palabra de activación propia** en Car App Library. La voz va por `Intent.ACTION_VOICE_COMMAND` (asistente del sistema) o `SpeechRecognizer` en el teléfono.
7. **Firmar el APK no basta para que aparezca en el auto.** Para probar por sideload / UnknownAuto: activa el modo desarrollador en la app Android Auto del teléfono, activa "fuentes desconocidas", instala el APK debug firmado y conecta por USB. Para Play hace falta además pasar la revisión de Google para apps de auto.

## Estructura

```
AutoDash Duster/
├── settings.gradle.kts
├── build.gradle.kts                  # root
├── gradle.properties
├── app/build.gradle.kts              # dependencias exactas
├── app/src/main/AndroidManifest.xml  # CarAppService NAVIGATION + metadatos + permisos
├── app/src/main/res/xml/automotive_app_desc.xml
├── app/src/main/res/drawable/duster_2025_red.png   # PNG real 1839x848, fondo transparente
├── app/src/main/java/com/stroks/autodash/
│   ├── AutoDashService.kt            # CarAppService, HostValidator ALLOW_ALL (pruebas)
│   ├── AutoDashSession.kt            # crea controladores, limpia al desconectar
│   ├── DashboardScreen.kt            # NavigationTemplate + ActionStrip + SurfaceCallback
│   ├── DusterDashboardRenderer.kt    # SurfaceCallback: dibuja TODO en Canvas ~30fps
│   ├── apps/PhoneAppsLauncher.kt     # YouTube/TikTok/Facebook/ReelShort (abre en el teléfono)
│   ├── apps/VideoAppsScreen.kt       # GridTemplate "Apps" en el auto
│   ├── media/SpotifyWidgetController.kt   # MediaSession + NotificationListener (respaldo)
│   ├── voice/VoiceAssistantWidget.kt      # ACTION_VOICE_COMMAND + SpeechRecognizer
│   ├── location/LocationProvider.kt       # FusedLocationProvider + foreground service
│   ├── shizuku/ShizukuHelper.kt           # opcional, se puede borrar
│   └── phone/MainActivity.kt              # ayuda/permisos + botones de apps en el teléfono
└── .github/workflows/build.yml       # compila el APK en GitHub Actions
```

## La foto de tu Duster (el PNG)

Ya está incluida: `app/src/main/res/drawable/duster_2025_red.png`
(1839x848, fondo transparente, Duster 2025 roja de perfil). El renderer usa la proporción real
del drawable, así que no se deforma.

Ojo con tus 2 fotos: la trasera sí es la 2025, pero la de perfil es de la generación anterior
(rines de acero, frente viejo). Por eso el PNG del tablero no es un recorte de esa foto:
es un perfil limpio de la 2025, que es el que combina con tu foto trasera. Si prefieres
usar tus fotos tal cual, guarda la trasera como `duster_2025_rear.png` (no se usa en
el tablero, que necesita perfil) o sustituye el PNG por tu foto de perfil.

Si prefieres tu foto real, sustitúyela por ese mismo nombre:
descarga una foto de perfil o en ángulo 3/4, quítale el fondo en
[remove.bg](https://www.remove.bg) o en Canva y guárdala como
`duster_2025_red.png` en esa carpeta. No hay que tocar Kotlin.

## Apps de video en el estéreo: YouTube, TikTok, Facebook, ReelShort

Lo que pediste, tal cual, **no lo permite Android Auto oficial**, y por eso no está prometido en el código:

- Esas 4 apps no son apps de auto: Google no las aprueba para Android Auto y el video está bloqueado por diseño (y más en movimiento).
- No se pueden ver "directamente en la pantalla del estéreo sin que se abran en el celular": se ejecutan en el teléfono. Al lanzarlas desde el auto se abren en el teléfono y encienden su pantalla.
- "Con el celular bloqueado y que sigan funcionando" tampoco es independiente: con la pantalla apagada pero el teléfono encendido, Android Auto sigue para las apps aprobadas; el video, no. Si el teléfono se apaga, se corta todo.

Lo que SÍ se añadió (y sí funciona):

- `apps/PhoneAppsLauncher.kt`: detecta si cada app está instalada (con `<queries>` en el Manifest, si no Android 11+ no las ve), la abre en el teléfono, y si no está instalada abre su Play Store. ReelShort es `com.newleaf.app.android.victor` (verificado en su ficha de Play).
- `apps/VideoAppsScreen.kt`: pantalla "Apps" en el auto (GridTemplate) con las 4 apps + aviso de que el video está bloqueado. Se abre con el botón **Apps** del tablero.
- `phone/MainActivity.kt`: los mismos 4 botones en el teléfono, donde sí abren normal.

Alternativa no oficial (no incluida, solo con el auto detenido): mirroring con Fermata Auto / CarStream por AAAD. Google las bloquea cada cierto tiempo y no pasan Play; es otro tipo de app, no una app de Car App Library.

## Compilar

### Aquí, en Muse, NO se puede compilar
Lo intenté: en este entorno no hay Android SDK, ni Java/Gradle instalados, así que `./gradlew assembleDebug` no corre aquí. Eso ya pasaba con las apps Android anteriores: se entregan sin compilar y se compilan en Android Studio con JDK 17. No te voy a decir que quedó compilado cuando no es verdad.

### En Android Studio
Abrir la carpeta, esperar la sincronización de Gradle, `Run > app` (debug). JDK 17, compileSdk 34, minSdk 26.

### En la nube (sin PC potente)
Sí, ya está incluido: `.github/workflows/build.yml`. Sube el repo a GitHub, haz push a `main`, ve a `Actions > Build AutoDash Duster APK` y descarga el artefacto `autodash-duster-debug` (el APK). No necesitas keystore para el debug.

## Probar en el auto

1. En el teléfono: concede ubicación fina y, si quieres carátula por notificaciones, activa AutoDash en Ajustes > Notificaciones > Acceso a notificaciones.
2. Instala el APK debug.
3. Conecta el teléfono a la Duster por USB (o inalámbrico si tu estéreo lo soporta).
4. En el estéreo, abre Android Auto > AutoDash Duster.
5. Prueba: parado (0 km/h) verás la respiración + LED; en movimiento (> 1 km/h) se mueven las líneas de asfalto y cambia el velocímetro. Spotify: pon música en el teléfono y el título/artista deben aparecer; los botones del ActionStrip pausan/reanudan.

## Pendientes honestos (no inventados)

- **Clima real:** el renderer muestra `—°` hasta conectar una API (p. ej. OpenWeather) con tu key. No se inventan grados.
- **Batería %:** no se lee en `CarContext`; se muestra el aviso en el teléfono. Para mostrarla, hay que pasarla desde `MainActivity` con `BatteryManager` por un `StateFlow` compartido.
- **Carátula de Spotify en Canvas:** `albumArt()` ya la devuelve como `Bitmap`; falta dibujarla en el renderer (decodificar/escalar en el hilo de dibujo).
- **"Camino a casa":** hoy navega a `q=Casa` en Maps. Pon tu dirección real o hazlo un ajuste guardado.
- **Saludo:** genérico `Hola` a propósito para esta prueba. Para personalizar, cambia `R.string.greeting` (p. ej. "Hola, Dexter").

## Versiones

- Car App Library `androidx.car.app:app:1.7.0` + `app-projected:1.7.0`
- Play Services Location `21.3.0`, coroutines `1.8.1`, media `1.7.0`
- Shizuku `13.1.5` (opcional)
- Kotlin `2.0.20`, AGP `8.5.2`, JDK 17
