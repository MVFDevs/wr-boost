<p align="center">
  <img src="docs/wrboost_logo.png" alt="WR Boost" width="420">
</p>
<p align="center">
  <img src="docs/wrboost_glyph.png" alt="WR Boost" width="64">
</p>

# WR Boost

![Android CI](https://github.com/MVFDevs/wr-boost/actions/workflows/android.yml/badge.svg)

**WR Boost** es una app Android que ayuda a optimizar el teléfono y **Wild Rift** para tener un rendimiento más estable (FPS más parejos, menos calor y menos consumo de fondo), **sin root** y **sin romper la funcionalidad del teléfono**.

Funciona en **cualquier teléfono o tablet Android** (Android 8.0 o superior): la app analiza el equipo, detecta qué opciones soporta realmente y ofrece solo las que puede aplicar, explicando antes qué se puede hacer y qué no en ese dispositivo. No requiere desbloquear el bootloader ni modificar particiones.

> Proyecto no oficial: no está afiliado a Riot Games, OnePlus, Xiaomi, Motorola ni al equipo de Shizuku. Wild Rift es una marca de Riot Games.

---

## Qué hace

- **Optimiza el sistema del teléfono**: ajusta el refresco de pantalla, animaciones, escaneo Wi-Fi/Bluetooth en segundo plano, datos móviles siempre activos, modo No molestar (DND) y, si el fabricante lo permite, ajustes extra de rendimiento (por ejemplo en OxygenOS/ColorOS: Shelf, optimización de red para esports y modo alto rendimiento).
- **Optimiza Wild Rift**: aplica perfiles **Estable 60 / Fluido 90 / Máximo 120** según la pantalla del equipo (fps objetivo, escalado de resolución y refresco de interfaz) y, en equipos que lo soportan (`cmd game`), fija el modo de juego, el override de FPS y el escalado de resolución de Wild Rift; además permite afinar el escalado con una barra deslizante limitada a los valores válidos del sistema (0,30 a 0,90).
- **Mantiene el perfil en OxygenOS/ColorOS**: en equipos OPlus, si Game Space revierte Wild Rift al modo rendimiento al abrir el juego (lo que deja el juego y el refresco en ~60 fps), un servicio en primer plano con notificación fija (*"WR Boost · Perfil activo"*) reaplica automáticamente el modo custom, los fps y el escalado mientras el perfil esté aplicado. Se apaga con **Restaurar todo**.
- **Cierra apps pesadas en segundo plano** con selección múltiple para liberar RAM antes de jugar.
- **Widget Optimizar Wild Rift**: widget de un toque (3×1) que reaplica el último perfil aplicado y cierra las apps de fondo; mientras trabaja muestra un spinner y "Optimizando…". Requiere Shizuku activo y un perfil ya aplicado.
- **Muestra el estado en vivo**: qué ajustes están aplicados, qué falta y qué no está soportado en el equipo.
- **Monitor de rendimiento**: FPS, frame pacing, GPU, temperaturas, PSS de Wild Rift, RAM libre y refresco activo, con grabación a CSV en segundo plano mientras juegas.
- **Análisis y recomendaciones**: analiza la última grabación del monitor (FPS medio/mínimo, jank, GPU, térmico, temperaturas, RAM) y recomienda ajustes concretos (bajar/subir preset, bajar/subir escalado, cerrar apps de fondo) con un botón para aplicar la recomendación dentro de la app.
- **Wizard inicial**: la primera vez que abres la app te guía por una introducción, el debloat opcional, las capacidades reales de tu equipo y te deja listo para optimizar Wild Rift. Si Shizuku no está listo, muestra un aviso con **Instalar Shizuku** (incluye el APK oficial v13.6.0 con SHA-256 verificado, o Play Store como alternativa) o un enlace a la guía oficial si falta activar la depuración inalámbrica. Se puede repetir desde **Equipo → Repetir guía**.
- **Interfaz en 3 destinos**: **Optimizar** reúne perfil, presets, escala, acciones y estado en una sola pantalla (con **Aplicar cambios** / **Re-aplicar perfil** según corresponda); **Monitor** agrupa la grabación en vivo y el análisis en sub-pestañas; **Equipo** concentra datos, herramientas y mantenimiento agrupados. Las filas de estado y Monitor incluyen una descripción breve de cada valor (FPS, jank, kswapd, PSS, etc.).
- **Debloat opcional y reversible**: deshabilita apps prescindibles de una lista curada y conservadora (solo las instaladas en tu equipo) para liberar recursos, con backup y reactivación con **Restaurar todo**. Si las apps principales del debloat ya están deshabilitadas, el paso lo indica con un aviso.
- **Reversible**: guarda los valores originales y con **Restaurar todo** vuelve todo a como estaba. No desinstala nada ni toca paquetes críticos del sistema (no rompe llamadas, cámara, teclado, launcher, etc.).
- **Reiniciar todo**: botón en la pantalla principal que restaura los ajustes originales, reactiva las apps deshabilitadas por el debloat, borra las preferencias de la app y vuelve al inicio del wizard.
- **Actualizaciones desde GitHub**: al abrir la app se consulta la última release de GitHub y, si hay una versión nueva, se muestra un aviso con las notas (una vez por versión). Este aviso automático se puede desactivar en **Equipo**; el botón **Buscar actualización** de la pantalla principal siempre está disponible y descarga e instala el APK mediante el instalador de Android (`PackageInstaller`).
- **Acerca de**: la app incluye un aviso visible de proyecto no oficial (sin afiliación con Riot Games ni fabricantes), licencia MIT, enlaces al repositorio y a Shizuku.

---

## Compatibilidad

Está pensada para **cualquier Android**, con degradación elegante según lo que soporte cada equipo:

| Tipo de equipo | Qué ofrece |
|---|---|
| **Cualquier Android** (con Shizuku) | Estado en vivo, escaneo Wi-Fi/BT, datos móviles, animaciones, refresco del sistema (Android 11+), apps de fondo, DND, monitor de FPS/temperaturas/RAM con CSV, backup/restaurar. |
| **Con `cmd game`** (Android moderno / varios OEM) | Además: modo de juego, override de FPS para Wild Rift, escalado de resolución configurable con presets y barra. |
| **OPlus** (OnePlus / OPPO / realme, OxygenOS / ColorOS) | Además: Shelf off, optimización de red esports, modo alto rendimiento y perfil activo que reaplica el modo custom/fps/escala al abrir Wild Rift si Game Space lo revierte. |
| **Xiaomi / HyperOS**, **Motorola / Android 11**, etc. | Detecta el fabricante, oculta lo que no aplica y lo lista en la sección "Qué se puede hacer en este equipo". En equipos sin `cmd game`, los FPS y gráficos de Wild Rift se cambian dentro del juego. |

Las capacidades detectadas se muestran en el paso correspondiente del wizard, con **"Se puede"** y **"No disponible"** para ese equipo, y quedan accesibles en la pestaña **Equipo → Ver qué se puede hacer en este equipo**.

### Probado en
- **OnePlus Pad (OPD2203)** — OxygenOS 16 / Android 16, Dimensity 9000, 8 GB RAM, panel 144 Hz.
- **Xiaomi 14T (2406APNFAG)** — HyperOS 3 / Android 16, MT6897, 12 GB RAM, panel 144 Hz.
- **Motorola Moto G Power (2022)** — Android 11, Helio G37, 4 GB RAM, panel 720×1600 90 Hz.

---

## Requisitos

- Teléfono o tablet Android 8.0+ (API 26+).
- [Shizuku](https://shizuku.rikka.app/) para ejecutar los ajustes con permisos de ADB sin root.
- Depuración inalámbrica activada en Opciones de desarrollador.
- APK de WR Boost: descárgala desde [Releases](https://github.com/MVFDevs/wr-boost/releases) (asset `WRBoost-vX.Y.Z.apk`).

## Instalación y uso

1. Instalar **WR Boost** (si no tienes Shizuku, la guía ofrece instalarlo desde la propia app con el APK oficial incluido; también puedes instalarlo desde Play Store).
2. En la tablet/teléfono: activar **Depuración inalámbrica**, abrir Shizuku y **Iniciar** (en Android 11+ con depuración inalámbrica; en equipos Xiaomi suele hacer falta activar también "Instalar vía USB" y "Depuración USB (ajustes de seguridad)").
3. Abrir **WR Boost** → aceptar el permiso de Shizuku y seguir el wizard (intro → debloat opcional → capacidades del equipo → listo).
4. En **Juegos** (solo Wild Rift) → elegir preset y, si aparece, mover la barra de escala de resolución.
5. Ir a **Estado** → **Re-aplicar perfil**. Para volver atrás: **Restaurar todo** (solo ajustes) o **Reiniciar todo y repetir la guía** (restaura ajustes y debloat, borra preferencias y vuelve al wizard).
6. Opcional: **Apps de fondo…**, **Activar No molestar**, **Equipo → Debloat**, y pestaña **Monitor** para grabar FPS/temperaturas a CSV (`Descargas/WRBoost/`).

**Si aparece Google Play Protect al actualizar:** es el análisis normal de Android para apps instaladas fuera de Play Store. Toca **Analizar app** y, cuando indique que la app parece segura, toca **Instalar**.

**Reinicio del dispositivo:** la app intenta re-aplicar el perfil al reiniciar solo si Shizuku ya está activo en ese momento (poco frecuente: normalmente hay que iniciar Shizuku a mano). Si Shizuku no está activo, no hace nada; abre la app y usa **Re-aplicar perfil**.

**Notificación "WR Boost · Perfil activo":** en equipos OPlus es normal verla mientras el perfil esté aplicado; corresponde al servicio que reaplica el modo custom/fps al abrir Wild Rift. Desaparece con **Restaurar todo** o al restaurar los ajustes.

Notas por OEM:
- **OxygenOS/ColorOS 16**: Shizuku necesita "Disable permission monitoring" activado en Opciones de desarrollador (oculto en español; se ve poniendo la app Ajustes en inglés). Game Space suele revertir el modo de juego a rendimiento al abrir Wild Rift; la app lo reaplica automáticamente mediante la notificación *"WR Boost · Perfil activo"* (puede tardar unos segundos tras entrar al juego).
- **HyperOS/MIUI**: activar "Instalar vía USB" y "Depuración USB (ajustes de seguridad)" para instalar por ADB y para que Shizuku funcione completo.
- **Android 11 o anterior**: no existe `cmd game`; la app aplica solo lo del sistema y avisa que los ajustes de FPS/gráficos se cambian dentro del juego.

---

## Seguridad y reversibilidad

- **Sin root**, sin bootloader, sin particiones.
- Solo se ejecutan comandos de un catálogo definido (no hay shell libre desde la UI).
- Antes de escribir se guarda el valor original; **Restaurar todo** lo devuelve.
- El debloat es manual y opcional: solo paquetes de una lista curada, nunca críticos (lista negra hard-codeada); se deshabilitan con `pm disable-user` y se reactivan con **Restaurar todo**. No se desinstala nada.
- No tiene telemetría, cuentas ni publicidad. Solo usa internet para consultar la última release en GitHub (`api.github.com` / `github.com`) y descargar el APK de actualización cuando el usuario lo acepta; el resto de la app funciona sin conexión. El aviso automático al abrir se puede desactivar en **Equipo**.
- **Registro de diagnóstico local** en **Equipo → Registro de diagnóstico**: guarda en la app los últimos resultados de aplicar/restaurar, debloat, perfil activo, actualizador e instalador de Shizuku (con códigos de error) para revisar fallos; se puede copiar o borrar y no se envía a ningún servidor.
- El instalador de Shizuku usa el APK oficial de Shizuku v13.6.0 (© RikkaApps, Apache License 2.0) incluido en `assets/shizuku.apk`, sin modificar ni re-firmar, y verifica su SHA-256 antes de instalarlo. La atribución y la licencia completa están en **Acerca de → Licencias de terceros**.
- En equipos OPLUS, mientras el perfil está aplicado se muestra una notificación fija (*"WR Boost · Perfil activo"*) correspondiente al servicio en primer plano que reaplica el modo de juego si Game Space lo revierte; se detiene con **Restaurar todo** o al restaurar.
- Los ajustes de FPS/escala/modo de juego dependen de que el equipo exponga `cmd game`; si no, se indica como no soportado.

## Monitor en segundo plano

- La grabación corre en un **servicio en primer plano** con notificación fija (*"WR Boost · Grabando monitor"*), así sigue muestreando mientras juegas Wild Rift.
- Cada muestra se guarda al instante en un CSV pendiente; al detener se publica en `Descargas/WRBoost/wrboost_AAAAMMDD_HHMMSS.csv` (columnas equivalentes al monitor de PC: FPS, frame pacing, GPU, térmico, temperaturas, PSS, RAM, Hz).
- Si el sistema mata el proceso igual, al volver a abrir la app se publica automáticamente la grabación pendiente y se avisa cuántas muestras se recuperaron.
- La pestaña Monitor sin grabar muestra los valores en vivo (sin servicio en segundo plano).

---

## Estructura del proyecto

```
game_optimizer/
├─ DISENO.md            documento de diseño y decisiones
├─ README.md            este archivo
├─ CHANGELOG.md         historial de cambios por versión
├─ LICENSE              licencia MIT
├─ WRBoost.apk          APK de release firmada
├─ .github/workflows/   CI (pruebas unitarias + build debug)
├─ docs/                logos vectoriales/PNG usados en este README
├─ app/src/test/        pruebas unitarias JUnit
├─ app/src/main/java/com/martin/wrboost/
│   ├─ Sh.java              shell vía Shizuku (UID shell)
│   ├─ DeviceProfile.java   detección de equipo, OEM y capacidades reales
│   ├─ Juegos.java          detección de Wild Rift
│   ├─ Cat.java             catálogo de checks, aplicar, backup y restaurar
│   ├─ Fondo.java           apps de fondo (top PSS, con lista protegida)
│   ├─ Debloat.java         lista curada de apps prescindibles + deshabilitar/habilitar
│   ├─ Monitor.java         métricas + exportación CSV
│   ├─ MonitorService.java  servicio en primer plano para grabar en segundo plano
│   ├─ PerfilService.java   servicio en primer plano (OPlus) que reaplica modo custom/fps/escala al abrir Wild Rift
│   ├─ Analisis.java        análisis de la última grabación y recomendaciones
│   ├─ BootReceiver.java    re-aplicar al reiniciar (si Shizuku ya está activo)
│   ├─ Updater.java         actualizador GitHub Releases + PackageInstaller
│   ├─ Ui.java              paleta, botones, tarjetas, filas e iconos compartidos
│   ├─ OptimizarPage.java   destino Optimizar (perfil, presets, escala, acciones y checks)
│   ├─ EquipoPage.java      destino Equipo (datos, herramientas, mantenimiento, diálogos)
│   ├─ MonitorPage.java     Monitor en vivo + grabación/muestreo en segundo plano
│   ├─ AnalisisPage.java    pestaña Análisis (estado vacío, resumen, recomendaciones)
│   ├─ WizardPage.java      wizard inicial (intro, debloat, capacidades, listo)
│   └─ MainActivity.java    coordinador (ciclo de vida, Shizuku, acciones, permisos)
├─ app/src/main/assets/
│   ├─ shizuku.apk          APK oficial de Shizuku v13.6.0 (Apache-2.0, sin modificar)
│   └─ shizuku_LICENSE.txt  licencia Apache 2.0 de Shizuku
├─ app/src/main/res/drawable/
│   ├─ wrboost_logo.xml     logo propio de WR Boost (emblema + texto)
│   ├─ wrboost_glyph.xml    emblema propio de WR Boost
│   └─ ic_launcher.xml      ícono de la app (emblema sobre fondo oscuro)
├─ tools/emu.ps1            emulador local para probar la UI
├─ app/src/main/res/values/strings.xml     español
├─ app/src/main/res/values-en/strings.xml  inglés
└─ app/build.gradle, build.gradle, settings.gradle, gradle.properties
```

## Compilar

Requiere JDK 17 y Android SDK 36 (`JAVA_HOME` y `ANDROID_HOME` apuntando a ellos). El Gradle wrapper descarga Gradle 8.11.1 automáticamente. Desde la raíz del repo:
```powershell
.\gradlew.bat assembleDebug
```
Instalar para desarrollo:
```powershell
adb -s <serial> install -r app\build\outputs\apk\debug\app-debug.apk
```
Pruebas unitarias:
```powershell
.\gradlew.bat testDebugUnitTest
```

Para publicar una release, compilar el APK firmado (`assembleRelease`) y copiarlo como `WRBoost.apk`:
```powershell
.\gradlew.bat assembleRelease
Copy-Item "app\build\outputs\apk\release\app-release.apk" "WRBoost.apk" -Force
```
La firma de release se toma de `game_optimizer/keystore.properties` (ignorado por git) y de la keystore estable que se guarda fuera del repositorio. Sin ese archivo, `assembleRelease` genera un APK sin firmar. Esa keystore y sus contraseñas deben respaldarse en un lugar seguro: si se pierden, no se pueden publicar actualizaciones que se instalen encima de la app existente (los usuarios tendrían que desinstalar y reinstalar).

## Verificación de descargas

Cada release publica el APK como `WRBoost-vX.Y.Z.apk`, su archivo `WRBoost-vX.Y.Z.apk.sha256` y el SHA-256 en las notas del release.

Reemplaza `X.Y.Z` por la versión descargada:
```powershell
$apk = "WRBoost-vX.Y.Z.apk"
Get-FileHash $apk -Algorithm SHA256
```
```bash
sha256sum -c WRBoost-vX.Y.Z.apk.sha256
```

## Licencia

MIT — ver [`LICENSE`](LICENSE). Copyright (c) 2026 Martín Vallejos (MVFDevs).

Terceros: incluye el APK oficial de Shizuku v13.6.0 © RikkaApps bajo Apache License 2.0 (`app/src/main/assets/shizuku_LICENSE.txt`).

La app se distribuye "tal cual", sin garantía; úsala bajo tu responsabilidad (modifica ajustes del sistema mediante Shizuku/ADB y es reversible con "Restaurar todo").
