# EagleCall Pro

![Android](https://img.shields.io/badge/Android-API%2024%E2%80%9336%20(Android%2010--15%2B)-3DDC84?style=for-the-badge&logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-2.4-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white)
![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?style=for-the-badge&logo=jetpackcompose&logoColor=white)
![Release](https://img.shields.io/badge/Release-v1.0.0-10B981?style=for-the-badge)
![License](https://img.shields.io/badge/Licencia-MIT%20%2F%20Uso%20Local-0F172A?style=for-the-badge)

**EagleCall Pro** es una aplicación nativa para Android desarrollada en **Kotlin** y **Jetpack Compose** cuya misión única es **grabar llamadas entrantes automáticamente en formato MP3 de alta calidad (192 kbps)**, garantizando operación **100% local**, persistencia continua en segundo plano y trazabilidad completa de cada registro.

---

## Características Principales

- **100% Privada y Offline:** Sin cuentas, sin servidores externos, sin analítica y sin costes en la nube. Todo el audio y su base de datos viven exclusivamente en tu dispositivo.
- **Codificación MP3 Nativa en Tiempo Real:** Captura PCM cruda (`44.1 kHz` / `16 kHz` fallback, Mono, `16-bit`) codificada en vivo mediante **LAME (`libmp3lame` JNI)** a `192 kbps`.
- **Motor Anti-Silencio para Android 10–15+:**
  - Disparo directo desde el contexto conectado de `CallAccessibilityService` (`AudioRecord.Builder.setContext` en API 31+ y `setPrivacySensitive(false)` en API 30+).
  - Cascada inteligente de fuentes: `VOICE_RECOGNITION` → `VOICE_COMMUNICATION` → `MIC`.
  - **Zero-Buffer Detector:** Analiza amplitud máxima y RMS durante los primeros 1.5 segundos (y `isClientSilenced` en API 29+); si el fabricante entrega ceros, conmuta en `< 200 ms` a la siguiente fuente sin perder audio útil.
  - **Ganancia Digital PCM (DSP):** Multiplicador configurable (`2.5x`, `3.0x`, `3.5x`) con *clamping* estricto a `[-32768, 32767]` para mantener nítida la voz remota del auricular.
- **Trazabilidad Completa en Room Database:** Guarda número telefónico, contacto resuelto, fecha/hora ISO 8601, duración en segundos, tamaño en bytes, `AudioSource` utilizada y estado (`COMPLETED`, `FAILED`, `CORRUPTED`).
- **Nomenclatura Estandarizada:** `INCOMING_[NUMERO_TELEFONO]_[YYYY-MM-DD_HH-mm-ss].mp3` (etiquetando llamadas ocultas como `UNKNOWN`).
- **Panel de Control y Reproductor Integrado:** Buscador por número, contacto o fecha, reproductor **Media3 ExoPlayer** con barra de progreso y velocidades `1x / 1.5x / 2x`, exportación segura vía `FileProvider` y visor de **Logs Técnicos Locales**.

---

## Arquitectura y Stack Tecnológico

* **Lenguaje y UI:** Kotlin + Jetpack Compose (Material 3) + Navigation Compose (`@Serializable`)
* **Arquitectura:** Clean Architecture + MVVM + Koin DI
* **Persistencia:** Room Database + KSP
* **Audio:** `AudioRecord` + `PcmDspProcessor` + LAME JNI (`com.github.axet:lame`) + Media3 ExoPlayer
* **Estabilidad Anti-Kill:** `ForegroundService` (`microphone|phoneCall`), `PARTIAL_WAKE_LOCK`, `CallAccessibilityService`, `BootCompletedReceiver` y `WatchdogWorker` (WorkManager cada 15 min)

Consulta la arquitectura detallada y el diagrama de flujo completo en [`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md).

---

## Guía de Instalación para Usuarios Finales (Paso a Paso)

### 1. Descargar el APK desde GitHub Releases
1. Entra a la pestaña **[Releases](../../releases)** de este repositorio.
2. Descarga el archivo **`EagleCall-Pro-v1.0.0-release.apk`** (y opcionalmente `SHA256SUMS.txt` para verificar su integridad).
3. Abre el `.apk` desde tu gestor de descargas o archivos en Android y autoriza **Instalar aplicaciones desconocidas** para tu navegador o explorador si el sistema lo solicita.

### 2. Superar el Aviso Preventivo de Google Play Protect
Al tratarse de una distribución directa fuera de Google Play que utiliza permisos de telefonía y audio:
1. Si aparece la ventana *"Aplicación bloqueada por Play Protect"* o *"No se reconoce al desarrollador"*, pulsa **Más detalles**.
2. Selecciona **Instalar de todas formas** (y verifica tu huella/PIN si el sistema lo pide).

### 3. Habilitar "Permitir ajustes restringidos" (Android 13, 14 y 15+)
Android bloquea por defecto la activación del **Servicio de Accesibilidad** en APKs instalados manualmente (*sideloading*). Para desbloquearlo:
1. Ve a **Ajustes** → **Aplicaciones** → **Ver todas las aplicaciones** → busca **EagleCall Pro**.
2. En la esquina superior derecha toca el menú de **tres puntos (⋮)**.
3. Pulsa **Permitir ajustes restringidos** y confirma con tu huella o PIN.
   *(Nota: Si ya intentaste activar Accesibilidad antes, regresa a la info de la app y el menú `⋮` ya aparecerá habilitado).*

### 4. Completar el Semáforo de Salud (Accesibilidad y Batería)
1. Abre la aplicación; verás el **Semáforo de Salud del Sistema**.
2. Concede todos los permisos estándar (`Teléfono`, `Registro de llamadas`, `Micrófono`, `Notificaciones`, `Contactos`).
3. Toca **Abrir Accesibilidad**, busca el servicio de la app dentro de *Aplicaciones instaladas / Servicios descargados* y **actívalo**.
4. Toca **Desactivar Ahorro** para excluir la app de las optimizaciones de batería.

#### Consejos Rápidos por Fabricante (Anti-Kill)
* **Xiaomi / Redmi / POCO (MIUI / HyperOS):** Entra a *Info de la app* → activa **Inicio automático (Autostart)** → en *Ahorro de batería* selecciona **Sin restricciones**. Fija la app con el candado en la vista de apps recientes.
* **Samsung (OneUI):** *Ajustes → Batería → Límites de uso en segundo plano → Aplicaciones nunca suspendidas* → agrega la app. En *Info de la app → Batería*, marca **No restringido**.
* **Motorola / Android Stock:** *Info de la app → Batería de la app* → selecciona **Sin restricciones**.

---

## Compilación y Automatización CI/CD

* El flujo de **GitHub Actions** está definido en [`.github/workflows/release.yml`](.github/workflows/release.yml).
* Para configurar tu llave de firma privada (`.jks`) y los 4 secretos necesarios en GitHub, sigue [`docs/SIGNING_SETUP.md`](docs/SIGNING_SETUP.md).
* Consulta el historial de versiones en [`CHANGELOG.md`](CHANGELOG.md).

---

## Aviso Legal y Privacidad

> **Uso Responsable y Cumplimiento Legal:** La grabación de llamadas telefónicas está regulada por las leyes locales, estatales y nacionales de privacidad y telecomunicaciones. En determinadas jurisdicciones es obligatorio informar o contar con el consentimiento expreso de una o ambas partes antes de grabar una conversación. **El usuario final es el único responsable** de verificar y cumplir la legislación vigente en su país o región al utilizar esta herramienta.
>
> **Privacidad Técnica:** EagleCall Pro procesa y almacena todas las grabaciones y registros exclusivamente en la memoria local del dispositivo. La aplicación no contiene rastreadores, telemetría ni conexiones a servidores remotos.
