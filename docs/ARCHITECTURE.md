# Arquitectura Técnica — EagleCall Pro

EagleCall Pro sigue una arquitectura **Clean Architecture + MVVM** orientada a operación **100% offline**, resiliencia frente a cierres del sistema (*anti-kill*) y trazabilidad auditada de cada llamada entrante en Android 10 a Android 15+ (API 29–36).

---

## 1. Diagrama de Flujo Completo de Captura y Persistencia

```mermaid
flowchart TD
    A[Llamada Entrante GSM/VoLTE] --> B[BootCompletedReceiver / CallStateObserver]
    B -->|IDLE -> RINGING| C[Captura número entrante + respaldo CallLog.Calls]
    B -->|IDLE -> OFFHOOK| Z[Llamada Saliente: Ignorada estrictamente]
    C -->|RINGING -> OFFHOOK| D[CallRecordingService Foreground: microphone|phoneCall]
    D --> E[Adquiere PARTIAL_WAKE_LOCK + Resuelve Contacto]
    D --> F{CallAccessibilityService conectado?}

    F -->|Sí - Ruta Principal| G[Dispara Mp3AudioRecorder desde Contexto AccessibilityService]
    F -->|No - Fallback| H[Dispara Mp3AudioRecorder desde CallRecordingService + Log WARN]

    G --> I[AudioRecord.Builder: setContext + setPrivacySensitive=false]
    H --> I

    I --> J[Fuente 1: VOICE_RECOGNITION 44.1kHz / 16kHz Mono 16-bit]
    J --> K{Zero-Buffer Detector 1.5s + isClientSilenced}
    K -->|Silencio o Ceros RMS < 1.5| L[Libera en < 200ms -> Fuente 2: VOICE_COMMUNICATION]
    L --> M{Zero-Buffer Detector 1.5s}
    M -->|Silencio o Ceros| N[Libera en < 200ms -> Fuente 3: MIC]

    K -->|Audio Real Detectado| O[PcmDspProcessor: Ganancia Digital 2.5x–3.5x + Clamping]
    M -->|Audio Real Detectado| O
    N --> O

    O --> P[LameMp3Encoder JNI: Codificación MP3 192 kbps en tiempo real]
    P --> Q[Archivo Local: INCOMING_NUMERO_YYYY-MM-DD_HH-mm-ss.mp3]

    B -->|OFFHOOK -> IDLE| R[Detiene AudioRecord + Flush/Close LAME + Libera WakeLock]
    Q --> R
    R --> S[(Room Database: CallRecordingEntity + DiagnosticLogEntity)]
    S --> T[RecordingsListScreen: Buscador, ExoPlayer 1x/1.5x/2x y FileProvider]
```

---

## 2. Capas del Proyecto

| Capa | Paquete | Responsabilidad |
| :--- | :--- | :--- |
| **Presentation** | `com.example.presentation.*` | Jetpack Compose (Material 3), `PermissionHealthScreen` (Semáforo de 7 puntos), `RecordingsListScreen` (buscador, reproductor ExoPlayer, logs técnicos) y ViewModels con `StateFlow`. |
| **Domain** | `com.example.domain.*` | Modelos puros (`CallRecording`, `DiagnosticLog`, `SystemHealthStatus`), interfaz `RecordingRepository` y Casos de Uso (`ObserveRecordingsUseCase`, `DeleteRecordingUseCase`, `ExportRecordingUseCase`, `CheckSystemHealthUseCase`). |
| **Data** | `com.example.data.*` | Base de datos local **Room** (`CallVaultDatabase`), DAOs reactivos con `Flow` (`CallRecordingDao`, `DiagnosticLogDao`) e implementación `RecordingRepositoryImpl`. |
| **Audio Engine** | `com.example.audio.*` | `Mp3AudioRecorder` (cascada anti-silencio + Zero-Buffer Detector), `PcmDspProcessor` (análisis RMS/amplitud y ganancia clamped), `LameMp3Encoder` (JNI `libmp3lame`), `AudioPlaybackManager` (Media3 ExoPlayer) y `AudioGainPreferences`. |
| **Service & Anti-Kill** | `com.example.service.*` | `CallAccessibilityService` (propietario de captura de audio), `CallRecordingService` (`ForegroundService` con `PARTIAL_WAKE_LOCK`), `CallStateObserver` (`TelephonyCallback` / `PhoneStateListener`), `BootCompletedReceiver` y `WatchdogWorker` (WorkManager cada 15 min). |
| **DI & Utils** | `com.example.di`, `com.example.util` | Inyección de dependencias con **Koin**, `FileNamingHelper`, `ContactNameResolver` y `PermissionHealthChecker`. |

---

## 3. Tabla Explicativa de Permisos Requeridos

| Permiso / Ajuste Especial | Nivel / Tipo | Propósito Técnico Exacto |
| :--- | :--- | :--- |
| `READ_PHONE_STATE` | Runtime (Crítico) | Permite registrar `TelephonyCallback` (API 31+) / `PhoneStateListener` para detectar transiciones `RINGING` → `OFFHOOK` → `IDLE`. |
| `READ_CALL_LOG` | Runtime (Crítico) | Obligatorio desde Android 9+ para leer `EXTRA_INCOMING_NUMBER` y consultar el número entrante reciente si el operador lo oculta en el callback. |
| `RECORD_AUDIO` | Runtime (Crítico) | Requerido por `AudioRecord` y por el tipo de servicio en primer plano `FOREGROUND_SERVICE_MICROPHONE`. |
| `POST_NOTIFICATIONS` | Runtime (Android 13+, Crítico) | Muestra la notificación persistente obligatoria del `ForegroundService` de escucha y grabación activa. |
| `READ_CONTACTS` | Runtime (Recomendado) | Cruza el número telefónico entrante contra `ContactsContract.PhoneLookup` para mostrar el nombre del contacto en el historial. |
| `FOREGROUND_SERVICE` / `_MICROPHONE` / `_PHONE_CALL` | Install-time (Crítico) | Declara explícitamente ante Android 14/15 (`API 34+`) los tipos permitidos del servicio persistente en segundo plano. |
| `WAKE_LOCK` | Install-time | Permite adquirir `PowerManager.PARTIAL_WAKE_LOCK` exclusivamente durante una llamada activa para evitar suspensión de CPU con pantalla apagada. |
| `RECEIVE_BOOT_COMPLETED` | Install-time | Habilita `BootCompletedReceiver` para reactivar el servicio automáticamente al encender o actualizar el dispositivo. |
| **Servicio de Accesibilidad** (`CallAccessibilityService`) | Ajuste Especial (Crítico) | Habilita la captura de audio durante llamadas en Android 10–15 al instanciar `AudioRecord` desde el contexto activo del servicio de accesibilidad (`canRetrieveWindowContent="false"`). |
| **Ignorar Optimizaciones de Batería** (`REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`) | Ajuste Especial (Crítico) | Evita que *Doze Mode* o capas agresivas (MIUI, OneUI, ColorOS) terminen `CallRecordingService` o retrasen el `WatchdogWorker`. |
