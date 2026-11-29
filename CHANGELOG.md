# Registro de Cambios (Changelog)

Todos los cambios notables de **EagleCall Pro** se documentan en este archivo siguiendo el estándar [Keep a Changelog](https://keepachangelog.com/es-ES/1.0.0/) y [Versionado Semántico](https://semver.org/lang/es/).

## [v1.0.0] - 2026-11-29

### Añadido
- **Motor de Captura MP3 en Tiempo Real (`Mp3AudioRecorder` + LAME JNI):** Grabación directa desde buffer PCM (`44100 Hz` con fallback automático a `16000 Hz`, Mono, `16-bit`) a formato `.mp3` nativo de alta calidad (`192 kbps`).
- **Arquitectura Anti-Silencio Vinculada a Accesibilidad:** `CallAccessibilityService` actúa como propietario y disparador directo de `AudioRecord` (con `AudioRecord.Builder.setContext` en API 31+ y `setPrivacySensitive(false)` en API 30+) usando la cascada `VOICE_RECOGNITION` → `VOICE_COMMUNICATION` → `MIC`.
- **Detector Activo de Buffer en Cero (Zero-Buffer Detector):** Análisis RMS y de amplitud máxima sobre los primeros 1.5 segundos + verificación de `isClientSilenced` (Android 10+), saltando automáticamente al siguiente `AudioSource` en menos de 200 ms cuando el fabricante bloquea una fuente.
- **Ganancia Digital PCM (DSP):** Amplificador configurable (`2.5x`, `3.0x`, `3.5x`) con *clamping* estricto `[-32768, 32767]` para captar con nitidez la voz remota sin distorsión ni clipping.
- **Detección Exclusiva de Llamadas Entrantes (`CallStateObserver`):** Máquina de estados con `TelephonyCallback` (API 31+) y `PhoneStateListener` (API < 31) + respaldo `CallLog.Calls`, ignorando llamadas salientes.
- **Supervivencia Anti-Kill:** `ForegroundService` con tipos declarados `microphone|phoneCall`, `PARTIAL_WAKE_LOCK` durante la grabación, `BootCompletedReceiver` (`BOOT_COMPLETED`, `QUICKBOOT_POWERON`, `PHONE_STATE`) y `WatchdogWorker` periódico con WorkManager cada 15 minutos.
- **Trazabilidad Total y Base de Datos Local (`Room`):** Registro inmutable de `phoneNumber`, `contactName`, `timestampStart`, `formattedDate` (ISO 8601), `durationSeconds`, `filePath`, `fileSizeBytes`, `audioSourceUsed` y `status` (`COMPLETED`, `FAILED`, `CORRUPTED`), con nomenclatura estricta `INCOMING_[NUMERO]_[YYYY-MM-DD_HH-mm-ss].mp3`.
- **Semáforo de Salud del Sistema (`PermissionHealthScreen`):** Verificación en vivo de los 7 permisos críticos y especiales (`READ_PHONE_STATE`, `READ_CALL_LOG`, `RECORD_AUDIO`, `POST_NOTIFICATIONS`, `READ_CONTACTS`, Servicio de Accesibilidad y Exención de Batería).
- **Dashboard Jetpack Compose (Material 3):** Buscador en tiempo real por número, contacto o fecha, reproductor MP3 integrado con Media3 ExoPlayer (`Slider` y velocidades `1x` / `1.5x` / `2x`), exportación segura vía `FileProvider`, eliminación con confirmación y visor de logs técnicos locales.
