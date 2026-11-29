# Guía de Configuración de Firma Criptográfica (Keystore & GitHub Secrets)

Para que el flujo de **GitHub Actions** (`.github/workflows/release.yml`) compile y firme automáticamente cada APK de lanzamiento (`EagleCall-Pro-vX.Y.Z-release.apk`) con tu firma privada oficial, sigue esta guía una única vez.

> **Advertencia de Seguridad:** Nunca subas archivos `.jks`, `.keystore` ni contraseñas en texto plano al repositorio. Todo debe vivir exclusivamente en **GitHub Secrets**.

---

## Paso 1: Generar tu Llave Privada (`.jks`) con `keytool`

Ejecuta el siguiente comando en tu terminal (Linux, macOS o Windows) fuera de la carpeta del repositorio (por ejemplo, en tu directorio de usuario):

```bash
keytool -genkeypair -v \
  -keystore eaglecall-pro-release-key.jks \
  -alias upload \
  -keyalg RSA \
  -keysize 2048 \
  -validity 10000 \
  -storetype PKCS12
```

* Se te solicitará crear una contraseña para el almacén (`KEYSTORE_PASSWORD`), una contraseña para el alias (`KEY_PASSWORD`) y datos organizacionales (puedes dejar los campos opcionales con tu nombre o marca).
* Conserva el alias `upload` (coincide directamente con `app/build.gradle.kts`, aunque el workflow también soporta un alias personalizado mediante `KEY_ALIAS` + `apksigner`).
* Haz una copia de seguridad cifrada de `eaglecall-pro-release-key.jks` en un gestor de contraseñas o bóveda offline; si pierdes esta llave no podrás actualizar la app sobre instalaciones previas sin desinstalar.

---

## Paso 2: Convertir el Archivo `.jks` a Base64

### Linux
```bash
base64 -w 0 eaglecall-pro-release-key.jks > keystore_base64.txt
cat keystore_base64.txt
```

### macOS
```bash
base64 -i eaglecall-pro-release-key.jks | tr -d '\n' > keystore_base64.txt
cat keystore_base64.txt
```

### Windows (PowerShell)
```powershell
[Convert]::ToBase64String([IO.File]::ReadAllBytes("eaglecall-pro-release-key.jks")) | Set-Content -NoNewline keystore_base64.txt
Get-Content keystore_base64.txt
```

> Elimina `keystore_base64.txt` de tu disco después de copiarlo a GitHub Secrets (`rm keystore_base64.txt`).

---

## Paso 3: Registrar los 4 Secretos en GitHub

1. Abre tu repositorio en GitHub.
2. Ve a **Settings** → **Secrets and variables** → **Actions**.
3. Haz clic en **New repository secret** y crea exactamente estos **4 secretos**:

| Nombre del Secreto | Valor Esperado |
| :--- | :--- |
| `KEYSTORE_BASE64` | Contenido completo en una sola línea generado en el Paso 2. |
| `KEYSTORE_PASSWORD` | Contraseña del keystore definida en `keytool`. |
| `KEY_ALIAS` | Alias de la llave (recomendado: `upload`). |
| `KEY_PASSWORD` | Contraseña de la llave/alias definida en `keytool`. |

---

## Paso 4: Lanzar el Primer Release (`v1.0.0`)

Una vez configurados los 4 secretos, crea y empuja el tag desde tu terminal:

```bash
git add .
git commit -m "chore(release): preparar documentación y CI/CD v1.0.0"
git push origin main

git tag v1.0.0
git push origin v1.0.0
```

También puedes disparar la compilación manualmente desde la pestaña **Actions** → **Android Release CI/CD** → **Run workflow**.
