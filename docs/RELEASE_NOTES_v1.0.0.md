# Notas de Lanzamiento — EagleCall Pro v1.0.0

Lanzamiento inicial de producción de **EagleCall Pro**, diseñada para grabar llamadas entrantes automáticamente en formato **MP3 de alta calidad (192 kbps)** con almacenamiento 100% local, cero telemetría y trazabilidad completa.

---

### Novedades Principales (v1.0.0)
- **Motor Anti-Silencio para Android 10 a 15+:** Captura directa vinculada al contexto activo de `CallAccessibilityService` con cascada inteligente (`VOICE_RECOGNITION` → `VOICE_COMMUNICATION` → `MIC`).
- **Detector Activo de Buffer en Cero (Zero-Buffer Detector):** Analiza en tiempo real los primeros 1.5 segundos del flujo PCM y conmuta automáticamente en `< 200 ms` si el fabricante devuelve ceros o silencio.
- **Ganancia Digital PCM (DSP):** Amplificación configurable (`2.5x`, `3.0x`, `3.5x`) con protección anti-clipping antes de la codificación MP3 LAME nativa.
- **Supervivencia en Segundo Plano (Anti-Kill):** `ForegroundService` (`microphone|phoneCall`), `PARTIAL_WAKE_LOCK`, auto-arranque tras reinicio y `WatchdogWorker` periódico cada 15 minutos.
- **Trazabilidad y Reproductor Integrado:** Nomenclatura estricta `INCOMING_[NUMERO]_[YYYY-MM-DD_HH-mm-ss].mp3`, registro en **Room Database**, buscador instantáneo, reproductor Media3 ExoPlayer (`1x` / `1.5x` / `2x`), exportación vía `FileProvider` y visor de logs técnicos locales.

---

### Requisitos del Sistema
- **Sistema Operativo:** Android 10 a Android 15+ recomendado (compatibilidad técnica desde Android 7.0 / API 24 hasta API 36).
- **Almacenamiento:** Privado en el dispositivo (`Music/Recordings/CallLogs/`), sin uso de nube ni APIs externas.

---

### Primer Arranque (Checklist Semáforo)
1. Instala el APK siguiendo la guía de **Ajustes Restringidos** (Android 13–15+) descrita en el `README.md`.
2. Abre la aplicación y concede los permisos estándar en el **Semáforo de Salud del Sistema**.
3. Activa **Asistente de Audio** en *Ajustes → Accesibilidad → Aplicaciones instaladas*.
4. Concede la **Exención de Optimización de Batería** para evitar cierres en segundo plano.
5. Pulsa **Iniciar Protección Activa** cuando todos los indicadores críticos estén en verde.

---

### Verificación de Integridad (SHA-256)
Descarga `EagleCall-Pro-v1.0.0-release.apk` y verifica su hash contra el archivo `SHA256SUMS.txt` adjunto en este Release:

```bash
sha256sum -c SHA256SUMS.txt
```
