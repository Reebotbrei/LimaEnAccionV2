# Lima en Acción — Plataforma Móvil de Seguridad Ciudadana

Aplicación móvil nativa para **Android (Kotlin + Jetpack Compose)** y **API REST (Node.js + Express)** orientada a la seguridad vecinal en los **43 distritos de Lima Metropolitana**. Permite reportar incidentes geolocalizados en tiempo real, visualizar alertas cercanas sobre mapa interactivo y activar un flujo de auxilio SOS conectado a contactos de confianza y servicios de emergencia.

---

## Problema que resuelve

En situaciones de riesgo vecinal, los reportes ciudadanos suelen dispersarse en chats informales sin ubicación precisa, sin historial estructurado ni mecanismos confiables de auxilio. **Lima en Acción** centraliza el reporte rápido con geolocalización GPS, respaldo local *offline-first*, sincronización en tiempo real y controles de privacidad alineados con la Ley N.° 29733 (Protección de Datos Personales en Perú).

---

## Arquitectura del Sistema

```mermaid
flowchart LR
    A["App Android\nKotlin · Jetpack Compose\nClean Architecture + MVVM"] -->|Retrofit + OkHttp\nx-api-key| B["Backend REST API\nNode.js · Express 5\nAzure App Service"]
    A -->|Listener en vivo| C["Firebase Cloud Firestore"]
    A -->|Caché offline-first| D["SQLite / Room\nSharedPreferences"]
    B -->|Sincronización| C
    B -->|OTP 6 dígitos| E["Servicio SMTP\nNodemailer"]
    F["GitHub Actions\nCI/CD"] -->|Despliegue continuo| B
```

### Estructura modular del proyecto (`com.limaenaccion`)

- `main/` — Punto de entrada (`MainActivity`, `MainViewModel`, `MainScreen`).
- `core/` — Persistencia local (**Room** + **SQLite**), cliente de red (**Retrofit** / DTOs), gestión de sesión, preferencias, navegación, internacionalización (`ES`/`EN`) y sistema de diseño accesible (`theme/`, `ui/components/`).
- `feature_onboarding/` — Splash y solicitud progresiva de permisos de ubicación.
- `feature_auth/` — Registro, inicio de sesión con bloqueo por intentos fallidos, verificación y recuperación de contraseña por **OTP de 6 dígitos vía SMTP**.
- `feature_map/` — Mapa interactivo en tiempo real con **Google Maps Compose** y `FusedLocationProviderClient`.
- `feature_alerts/` — Feed comunitario de alertas con filtrado, cercanía, detalle de incidente y validaciones cívicas.
- `feature_reports/` — Reporte rápido geolocalizado con evidencia fotográfica opcional y modo anónimo.
- `feature_sos/` & `feature_emergency/` — Activación SOS con estados explícitos, llamada directa a emergencias (`105`, `116`) y notificación a contactos de auxilio.
- `feature_profile/` & `feature_settings/` — Gestión de perfil, historial de reportes, contactos de confianza, idioma (`ES`/`EN`), tamaño tipográfico, tema (**Claro / Oscuro / Daltónico Okabe-Ito**) y Términos y Condiciones.
- `backend/` — API REST en **Node.js + Express 5** con autenticación `bcryptjs`, middleware `x-api-key`, endpoints de autenticación/reportes/emergencias y envío de correos HTML con `nodemailer`.

---

## Stack Tecnológico

| Capa | Tecnologías |
| :--- | :--- |
| **Mobile (Android)** | Kotlin, Jetpack Compose (Material 3), Navigation Compose, Coroutines & StateFlow, Min SDK 24 |
| **Arquitectura y Calidad** | Clean Architecture + MVVM (package-by-feature), JUnit (`CivicFeedUnitTest`, `ReportRapidoUnitTest`, `SosHonestoUnitTest`), Android Accessibility Lint |
| **Persistencia y Red** | Room 2.6.1 (SQLite), SharedPreferences, Retrofit 2.9 + Gson, Firebase Cloud Firestore (BoM 33.5.1) |
| **Mapas y Ubicación** | Google Maps Compose 6.4, Play Services Maps & Location (`FusedLocationProviderClient`) |
| **Backend & Cloud** | Node.js, Express 5, `bcryptjs`, `nodemailer`, Microsoft Azure App Service, GitHub Actions CI/CD |

---

## Cómo ejecutar el proyecto

### 1. Aplicación Android
1. Clonar el repositorio y abrir la carpeta raíz en **Android Studio** (JDK 11+ / Gradle).
2. Configurar los archivos de credenciales locales (no versionados en texto sensible):
   - Colocar tu `google-services.json` de Firebase en `app/google-services.json`.
   - Definir tu clave de Google Maps en `app/src/main/res/values/strings.xml` (`google_maps_key`).
3. Ejecutar en emulador o dispositivo físico (Android 7.0+ / API 24+):
   ```bash
   ./gradlew assembleDebug
   ```
4. Correr las pruebas unitarias:
   ```bash
   ./gradlew testDebugUnitTest
   ```

### 2. Backend REST (`backend/`)
```bash
cd backend
npm install
npm start
```
El servidor inicia por defecto en `http://localhost:3000` (o en el puerto definido por `process.env.PORT` en Azure App Service). Para envío real de códigos OTP, configurar las variables de entorno `EMAIL_USER` y `EMAIL_PASS`.

---

## Autor

**Breider David Catashunga Peña** — [GitHub](https://github.com/Reebotbrei) · [LinkedIn](https://www.linkedin.com/in/breider-catashunga-ab2a8b375)
