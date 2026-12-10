# EscudoCaller — Bloqueador e Identificador de Llamadas y SMS para Android

Aplicación nativa de código abierto para Android (Kotlin + Jetpack Compose + Material 3 + Room + DataStore) diseñada para funcionar como **app predeterminada de Identificador y Bloqueo de Llamadas (`ROLE_CALL_SCREENING`)**.

## Funciones principales

1. **Reconocedor de llamadas nativo (`CallScreeningService`)**
   - Solicita el rol oficial `RoleManager.ROLE_CALL_SCREENING` para que Android delegue la verificación de todas las llamadas entrantes a la app.
2. **Dos modos principales de protección**
   - **Modo 1 — Silencio Extremo:** Bloquea automáticamente todas las llamadas entrantes excepto tus **Contactos agendados** y tu **Lista VIP**. Incluye horario automático nocturno y excepción opcional de emergencia por llamada repetida.
   - **Modo 2 — Identificador Interactivo:** Muestra una **tarjeta flotante arrastrable** sobre la llamada entrante (con respaldo automático por notificación interactiva) indicando número, categoría y botones inmediatos para **Bloquear**, **Agregar contacto**, **Marcar Empresarial** o **Reportar Spam**.
3. **Apartados de la interfaz**
   - **Inicio:** Selector visual de modo, estado de permisos/rol predeterminado, métricas de actividad y **simulador en vivo**.
   - **Llamadas:** Historial unificado de llamadas entrantes y bloqueadas clasificadas en **Spam**, **Empresariales**, **Contactos** y **Bloqueadas**, con buscador y hoja de acciones rápidas.
   - **SMS:** Mensajes clasificados en **Spam/Phishing**, **Empresariales** (con detección y copia en 1 toque de códigos **OTP**) y **Contactos agendados**, más alertas en tiempo real.
   - **Contactos:** Agenda sincronizada con buscador, filtro de favoritos **VIP**, llamada rápida y acceso directo para agregar contactos.
   - **Ajustes y Listas:** Tema **Claro / Oscuro / Sistema** (más botón rápido en la barra superior), **Lista Negra** (números y prefijos), **Lista VIP**, acción de bloqueo y horario automático.

## Requisitos y compilación

- **Android mínimo:** Android 10 (API 29)
- **Android objetivo:** Android 15 (API 35)
- **Ejecutar pruebas unitarias:**
  ```bash
  ./gradlew testDebugUnitTest
  ```
- **Compilar APK optimizado (R8, ~4.4 MB):**
  ```bash
  ./gradlew assembleRelease
  ```
- **Instalar en un celular Android conectado por USB:**
  ```bash
  adb install -r app/build/outputs/apk/release/app-release.apk
  ```

## Contribuir

Este proyecto es de código abierto bajo licencia **MIT** ([LICENSE](LICENSE)). Todos los cambios deben enviarse mediante **Pull Request** y requieren aprobación del mantenedor (`@markus80004`). Consulta [CONTRIBUTING.md](CONTRIBUTING.md).
