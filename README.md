<img src="docs/angels-icon.png" width="96" alt="Ícono de Angels" />

# Angels — Bloqueador e Identificador de Llamadas y SMS para Android

Aplicación nativa de código abierto para Android (**Kotlin + Jetpack Compose + Material 3 + Room + DataStore**) diseñada para funcionar como **app predeterminada de Identificador y Bloqueo de Llamadas (`ROLE_CALL_SCREENING`)**.

> 📲 **Descarga directa para Android (APK):** Ve a la sección de [**Releases**](https://github.com/markus80004/EscudoCaller/releases/latest) desde tu celular y descarga `Angels-v1.2.0-android.apk`.

## Capturas de pantalla

<table>
  <tr>
    <td align="center"><b>Inicio (Modo Oscuro)</b></td>
    <td align="center"><b>Inicio (Modo Claro)</b></td>
    <td align="center"><b>Tarjeta Flotante en Vivo</b></td>
  </tr>
  <tr>
    <td><img src="docs/screenshots/01-inicio-oscuro.png" width="250" alt="Inicio Modo Oscuro" /></td>
    <td><img src="docs/screenshots/02-inicio-claro.png" width="250" alt="Inicio Modo Claro" /></td>
    <td><img src="docs/screenshots/07-tarjeta-flotante.png" width="250" alt="Tarjeta flotante de identificador" /></td>
  </tr>
  <tr>
    <td align="center"><b>Llamadas por Categoría</b></td>
    <td align="center"><b>SMS con Detector Spam y OTP</b></td>
    <td align="center"><b>Contactos Agendados</b></td>
  </tr>
  <tr>
    <td><img src="docs/screenshots/03-llamadas.png" width="250" alt="Historial de llamadas entrantes" /></td>
    <td><img src="docs/screenshots/04-sms.png" width="250" alt="Mensajes SMS clasificados" /></td>
    <td><img src="docs/screenshots/05-contactos.png" width="250" alt="Contactos agendados" /></td>
  </tr>
  <tr>
    <td align="center"><b>Llamada Entrante (App de Teléfono)</b></td>
    <td align="center"><b>Llamada en Curso</b></td>
    <td align="center"><b>Marcador</b></td>
  </tr>
  <tr>
    <td><img src="docs/screenshots/08-llamada-entrante.png" width="250" alt="Pantalla de llamada entrante de Angels" /></td>
    <td><img src="docs/screenshots/09-llamada-en-curso.png" width="250" alt="Llamada en curso con silencio, teclado, altavoz y espera" /></td>
    <td><img src="docs/screenshots/10-marcador.png" width="250" alt="Marcador de Angels" /></td>
  </tr>
  <tr>
    <td align="center"><b>Eliminar Contacto</b></td>
    <td align="center"><b>Categorías de Contactos</b></td>
    <td align="center"><b>Ajustes, Apariencia y Listas</b></td>
  </tr>
  <tr>
    <td><img src="docs/screenshots/11-eliminar-contacto.png" width="250" alt="Hoja de contacto con opción Eliminar contacto" /></td>
    <td><img src="docs/screenshots/12-categorias.png" width="250" alt="Elegir contactos de la categoría Familia" /></td>
    <td><img src="docs/screenshots/06-ajustes.png" width="250" alt="Ajustes y listas" /></td>
  </tr>
</table>

## Funciones principales

1. **Reconocedor de llamadas nativo (`CallScreeningService`)**
   - Solicita el rol oficial `RoleManager.ROLE_CALL_SCREENING` para que Android delegue la verificación y bloqueo de todas las llamadas entrantes a Angels.
2. **Dos modos principales de protección**
   - **Modo 1 — Silencio Extremo:** Bloquea automáticamente todas las llamadas entrantes excepto tus **Contactos agendados** y tu **Lista VIP**. Incluye horario nocturno automático y excepción opcional de emergencia por llamada repetida.
   - **Modo 2 — Identificador Interactivo:** Muestra una **tarjeta flotante arrastrable** sobre la llamada entrante (con respaldo por notificación interactiva) indicando número, categoría y botones rápidos para **Bloquear**, **Agregar contacto**, **Marcar Empresarial** o **Reportar Spam**.
3. **Apartados de la interfaz**
   - **Inicio:** Selector de modo (Silencio Extremo / Identificador / Pausado), estado del rol predeterminado, métricas de actividad y **simulador en vivo** para probar ambos modos al instante.
   - **Llamadas:** Historial unificado de llamadas entrantes y bloqueadas filtrables por **Todas**, **Spam**, **Empresariales**, **Contactos** y **Bloqueadas**.
   - **SMS:** Bandeja clasificada automáticamente en **Spam / Phishing**, **Empresariales** (con extracción y copia en 1 toque de códigos **OTP**) y **Contactos agendados**, más alertas en tiempo real.
   - **Contactos:** Agenda sincronizada con buscador, favoritos **VIP**, llamada rápida, acceso directo para agendar nuevos contactos, **categorías propias** (Familia, Amigos, Trabajo…) para agrupar y filtrar contactos, y opción para **eliminar contactos** (con confirmación).
   - **Ajustes y Listas:** Botón instantáneo de **modo claro / oscuro** (y selector `Sistema / Claro / Oscuro`), **Lista Negra** (números exactos y bloqueo por prefijos), **Lista VIP**, acción al bloquear (rechazar silenciosamente o solo silenciar) y horario automático.
4. **App de Teléfono propia (opcional, `ROLE_DIALER`)**
   - Reemplaza la pantalla de llamada del sistema: llamada entrante con categoría y **Bloquear y rechazar**, llamada en curso (silencio, teclado de tonos, altavoz/Bluetooth, espera y cambio de llamada), selector de SIM, sensor de proximidad y marcador propio.

## Arquitectura y rendimiento

- **UI:** Jetpack Compose + Material 3 con estados acotados por ruta, modelos `@Immutable` y transiciones rápidas.
- **Datos:** Room + DataStore Preferences + lectura paralela (`async`/`await`) con índice hash `O(1)` para coincidencias telefónicas internacionales y locales.
- **Compilación optimizada:** R8 (`minifyEnabled` + `shrinkResources`) generando un APK ligero (~4.4 MB).

## Requisitos y compilación

- **Android mínimo:** Android 10 (API 29)
- **Android objetivo:** Android 15 (API 35)
- **Ejecutar pruebas unitarias:**
  ```bash
  ./gradlew testDebugUnitTest
  ```
- **Compilar APK optimizado (R8):**
  ```bash
  ./gradlew assembleRelease
  ```
- **Instalar en un celular Android conectado por USB:**
  ```bash
  adb install -r app/build/outputs/apk/release/app-release.apk
  ```

## Licencia y contribuciones

Proyecto de código abierto bajo licencia **MIT** ([LICENSE](LICENSE)).

Cualquier persona puede clonar o hacer fork del código, pero **todos los cambios deben enviarse mediante Pull Request y requieren revisión y aprobación del mantenedor (`@markus80004`)**. Consulta [CONTRIBUTING.md](CONTRIBUTING.md).
