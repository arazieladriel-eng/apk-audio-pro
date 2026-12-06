# AUDIO PRO — Android

Proyecto inicial de reproductor musical nativo para Android, preparado para abrirse en Android Studio.

## Incluye
- Reproducción de archivos de audio elegidos mediante el selector seguro de Android.
- Reproducción online de URLs HTTPS directas compatibles con Media3.
- Servicio MediaSession para reproducción en segundo plano y controles multimedia del sistema/pantalla bloqueada.
- Consulta de letras en LRCLIB cuando hay conexión y coincidencia disponible.
- Activación del efecto Equalizer del sistema cuando el dispositivo lo permite.
- Interfaz oscura premium con Jetpack Compose.

## Requisitos para compilar
- Android Studio actualizado.
- JDK 17.
- Android SDK Platform 35.
- Conexión a Internet para descargar dependencias Gradle.

## Crear el APK
1. Descomprime el ZIP.
2. Abre la carpeta `AUDIO_PRO_Android` desde Android Studio.
3. Espera a que termine la sincronización de Gradle.
4. Selecciona **Build > Build Bundle(s) / APK(s) > Build APK(s)**.
5. El APK de depuración se genera en:
   `app/build/outputs/apk/debug/app-debug.apk`
6. Copia ese APK al Redmi Note 15 Pro y ábrelo para instalarlo. Si Android lo solicita, autoriza la instalación desde esa fuente.

Para generar un APK de distribución firmado, usa **Build > Generate Signed Bundle / APK** y crea tu propia clave de firma. No compartas esa clave.

## Notas y límites de esta primera versión
- El streaming admite enlaces directos de audio o streams compatibles; no integra Spotify, YouTube Music ni servicios que requieren autenticación/licencia propia.
- La consulta de letras usa LRCLIB y depende de la disponibilidad de su servicio y de que exista una coincidencia.
- La vista de carátula usa un arte genérico en esta base inicial. La extracción de carátulas embebidas y la biblioteca automática por carpetas quedan como siguiente mejora.
- La interfaz muestra el interruptor del ecualizador del sistema. Los controles finos por banda y presets se deben implementar y probar según el hardware/efecto de audio del Redmi.
- El comportamiento de notificaciones y controles de pantalla bloqueada depende también de los permisos y ajustes de batería de MIUI/HyperOS.
- Para el selector de archivos se usa Storage Access Framework, por lo que no hace falta pedir acceso general a todos los archivos.
