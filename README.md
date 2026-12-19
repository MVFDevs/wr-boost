# WR Boost

**WR Boost** es una app Android que ayuda a optimizar el teléfono y **Wild Rift** para tener un rendimiento más estable (FPS más parejos, menos calor y menos consumo de fondo), **sin root** y **sin romper la funcionalidad del teléfono**.

Funciona en **cualquier teléfono o tablet Android** (Android 8.0 o superior): la app analiza el equipo, detecta qué opciones soporta realmente y ofrece solo las que puede aplicar, explicando antes qué se puede hacer y qué no en ese dispositivo. No requiere desbloquear el bootloader ni modificar particiones.

> Proyecto no oficial: no está afiliado a Riot Games, OnePlus, Xiaomi, Motorola ni al equipo de Shizuku. Wild Rift es una marca de Riot Games.

---

## Qué hace

- **Optimiza el sistema del teléfono**: ajusta el refresco de pantalla, animaciones, escaneo Wi-Fi/Bluetooth en segundo plano, datos móviles siempre activos, modo No molestar (DND) y, si el fabricante lo permite, ajustes extra de rendimiento (por ejemplo en OxygenOS/ColorOS: Shelf, optimización de red para esports y modo alto rendimiento).
- **Optimiza Wild Rift**: aplica perfiles **Estable 60 / Fluido 90 / Máximo 120** según la pantalla del equipo (fps objetivo, escalado de resolución y refresco de interfaz) y, en equipos que lo soportan (`cmd game`), fija el modo de juego, el override de FPS y el escalado de resolución de Wild Rift; además permite afinar el escalado con una barra deslizante limitada a los valores válidos del sistema (0,30 a 0,90).
- **Cierra apps pesadas en segundo plano** con selección múltiple para liberar RAM antes de jugar.
- **Muestra el estado en vivo**: qué ajustes están aplicados, qué falta y qué no está soportado en el equipo.
- **Monitor de rendimiento**: FPS, frame pacing, GPU, temperaturas, PSS de Wild Rift, RAM libre y refresco activo, con grabación a CSV en segundo plano mientras jugás.
- **Análisis y recomendaciones**: analiza la última grabación del monitor (FPS medio/mínimo, jank, GPU, térmico, temperaturas, RAM) y recomienda ajustes concretos (bajar/subir preset, bajar/subir escalado, cerrar apps de fondo) con un botón para aplicar la recomendación dentro de la app.
- **Reversible**: guarda los valores originales y con **Restaurar todo** vuelve todo a como estaba. Tampoco desactiva apps ni toca componentes críticos del sistema (no rompe llamadas, cámara, teclado, launcher, etc.).

---

## Compatibilidad

Está pensada para **cualquier Android**, con degradación elegante según lo que soporte cada equipo:

| Tipo de equipo | Qué ofrece |
|---|---|
| **Cualquier Android** (con Shizuku) | Estado en vivo, escaneo Wi-Fi/BT, datos móviles, animaciones, refresco del sistema (Android 11+), apps de fondo, DND, monitor de FPS/temperaturas/RAM con CSV, backup/restaurar. |
| **Con `cmd game`** (Android moderno / varios OEM) | Además: modo de juego, override de FPS para Wild Rift, escalado de resolución configurable con presets y barra. |
| **OPlus** (OnePlus / OPPO / realme, OxygenOS / ColorOS) | Además: Shelf off, optimización de red esports, modo alto rendimiento y ajustes de Game Space. |
| **Xiaomi / HyperOS**, **Motorola / Android 11**, etc. | Detecta el fabricante, oculta lo que no aplica y lo lista en el aviso "Qué se puede hacer en este equipo". En equipos sin `cmd game`, los FPS y gráficos de Wild Rift se cambian dentro del juego. |

Antes de aplicar nada, la primera vez que conecta Shizuku muestra un aviso con **"Se puede"** y **"No disponible"** para ese equipo, y queda accesible en la pestaña **Equipo → Ver qué se puede hacer acá**.

### Probado en
- **OnePlus Pad (OPD2203)** — OxygenOS 16 / Android 16, Dimensity 9000, 8 GB RAM, panel 144 Hz.
- **Xiaomi 14T (2406APNFAG)** — HyperOS 3 / Android 16, MT6897, 12 GB RAM, panel 144 Hz.
- **Motorola Moto G Power (2022)** — Android 11, Helio G37, 4 GB RAM, panel 720×1600 90 Hz.

---

## Requisitos

- Teléfono o tablet Android 8.0+ (API 26+).
- [Shizuku](https://shizuku.rikka.app/) para ejecutar los ajustes con permisos de ADB sin root.
- Depuración inalámbrica activada en Opciones de desarrollador.
- APK de WR Boost: descargala desde [Releases](https://github.com/MVFDevs/wr-boost/releases) (`WRBoost-v0.1.0.apk`).

## Instalación y uso

1. Instalar **Shizuku** y **WR Boost**.
2. En la tablet/teléfono: activar **Depuración inalámbrica**, abrir Shizuku y **Iniciar** (en Android 11+ con depuración inalámbrica; en equipos Xiaomi suele hacer falta activar también "Instalar vía USB" y "Depuración USB (ajustes de seguridad)").
3. Abrir **WR Boost** → aceptar el permiso de Shizuku.
4. Leer el aviso **"Qué se puede hacer en este equipo"**.
5. Ir a **Juegos** (solo Wild Rift) → elegir preset y, si aparece, mover la barra de escala de resolución.
6. Ir a **Estado** → **Re-aplicar perfil**. Para volver atrás: **Restaurar todo**.
7. Opcional: **Apps de fondo…**, **Activar No molestar**, y pestaña **Monitor** para grabar FPS/temperaturas a CSV (`Descargas/WRBoost/`).

Notas por OEM:
- **OxygenOS/ColorOS 16**: Shizuku necesita "Disable permission monitoring" activado en Opciones de desarrollador (oculto en español; se ve poniendo la app Ajustes en inglés).
- **HyperOS/MIUI**: activar "Instalar vía USB" y "Depuración USB (ajustes de seguridad)" para instalar por ADB y para que Shizuku funcione completo.
- **Android 11 o anterior**: no existe `cmd game`; la app aplica solo lo del sistema y avisa que los ajustes de FPS/gráficos se cambian dentro del juego.

---

## Seguridad y reversibilidad

- **Sin root**, sin bootloader, sin particiones.
- Solo se ejecutan comandos de un catálogo definido (no hay shell libre desde la UI).
- Antes de escribir se guarda el valor original; **Restaurar todo** lo devuelve.
- No se desactiva debloat ni apps del sistema; no se tocan paquetes críticos.
- No pide permisos de red ni tiene telemetría: la app es 100 % offline.
- Los ajustes de FPS/escala/modo de juego dependen de que el equipo exponga `cmd game`; si no, se indica como no soportado.

## Monitor en segundo plano

- La grabación corre en un **servicio en primer plano** con notificación fija (*"WR Boost · Grabando monitor"*), así sigue muestreando mientras jugás Wild Rift.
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
├─ WRBoost.apk          APK compilada
├─ app/src/main/java/com/martin/wrboost/
│   ├─ Sh.java              shell vía Shizuku (UID shell)
│   ├─ DeviceProfile.java   detección de equipo, OEM y capacidades reales
│   ├─ Juegos.java          detección de Wild Rift
│   ├─ Cat.java             catálogo de checks, aplicar, backup y restaurar
│   ├─ Fondo.java           apps de fondo (top PSS, con lista protegida)
│   ├─ Monitor.java         métricas + exportación CSV
│   ├─ MonitorService.java  servicio en primer plano para grabar en segundo plano
│   ├─ Analisis.java        análisis de la última grabación y recomendaciones
│   ├─ BootReceiver.java    re-aplicar al reiniciar (si Shizuku ya está activo)
│   └─ MainActivity.java    UI (Estado / Juegos / Equipo / Monitor / Análisis) + permisos Shizuku
├─ app/src/main/res/values/strings.xml     español
├─ app/src/main/res/values-en/strings.xml  inglés
└─ app/build.gradle, build.gradle, settings.gradle, gradle.properties
```

## Compilar

Requiere JDK 17, Android SDK 36 y Gradle 8.11.1:
```powershell
$tool = "$env:TEMP\opencode\android-build"
$env:JAVA_HOME = (Get-ChildItem "$tool\jdk_extract" -Directory | Select-Object -First 1).FullName
$env:ANDROID_HOME = "$tool\sdk"
& "$tool\gradle\gradle-8.11.1\bin\gradle.bat" -p "game_optimizer" assembleDebug
```
Instalar:
```powershell
adb -s <serial> install -r game_optimizer\app\build\outputs\apk\debug\app-debug.apk
```

## Licencia

MIT — ver [`LICENSE`](LICENSE). Copyright (c) 2026 Martín Vallejos (MVFDevs).

La app se distribuye "tal cual", sin garantía; usala bajo tu responsabilidad (modifica ajustes del sistema mediante Shizuku/ADB y es reversible con "Restaurar todo").
