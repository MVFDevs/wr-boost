# WR Boost (`com.martin.wrboost`)

App Android (Java, Shizuku, sin root) para detectar el dispositivo y optimizar juegos con acciones reversibles.
Diseño completo en `DISENO.md`.

## Estado: Fases 0–2 (completadas y probadas en OnePlus Pad OPD2203 con OxygenOS 16 y Xiaomi 14T con HyperOS 3.0 / Android 16)

Probado en Xiaomi 14T (MT6897, 12 GB, panel 144 Hz): detecta OEM/Xiaomi, `cmd game` con fps+escala+modo custom funciona (el resto de acciones Oplus no aparecen y el aviso de capacidades las lista como "No disponible"). En HyperOS, para instalar por ADB y para Shizuku/inyección de entrada hay que activar en Opciones de desarrollador "Instalar vía USB" y "Depuración USB (ajustes de seguridad)"; Shizuku se puede iniciar desde PC con el comando de "Ver comando" (`adb shell <ruta>/lib/arm64/libshizuku.so`).

Probado en Motorola Moto G Power 2022 (MT6765 Helio G37, ~4 GB RAM, Android 11 / API 30, panel 720x1600 90/60 Hz): sin `cmd game` (no existe el servicio en Android 11) ni match-content-rate; la app muestra solo acciones genéricas (escaneo Wi-Fi/BT, datos móviles, animaciones, refresco min/peak 90, DND, apps de fondo, monitor/térmico, backup) y oculta las filas de juego/escala/refresco no soportadas. En Android 11 los ajustes de FPS/gráficos de Wild Rift se cambian dentro del juego. Shizuku se inició por ADB con el comando de "Ver comando".

Incluye:
- **Estado**: checks en vivo (escaneo Wi-Fi/BT, datos móviles, animaciones 0,5x, match-content-rate, refresco del sistema, Shelf, red esports, alto rendimiento, DND, modo y config de Game Space del juego elegido) + **Re-aplicar perfil**, **Restaurar todo**, **Apps de fondo…** y **Activar/Desactivar No molestar**.
- **Apps de fondo**: lista las apps con icono en el launcher que consumen más RAM en segundo plano (top PSS, excluye sistema, launcher, teclado, juego elegido, Shizuku, Game Space/Asistente de juegos y app propia), con selección múltiple y `am force-stop`.
- **DND**: `cmd notification set_dnd priority|off` (se muestra como fila informativa y botón; no forma parte del preset).
- **Juego**: la app trabaja únicamente con **Wild Rift** (`com.riotgames.league.wildrift`); si no está instalado lo indica y solo aplica ajustes del sistema. Presets **Estable 60 / Fluido 90 / Máximo 120** según panel (fps, escala, Hz de UI).
- **Barra de escalado de resolución**: lee las opciones válidas de `cmd game help` (`--downscale [...]`, p.ej. 0.30–0.90 en pasos de 0.05) y la muestra solo si el equipo soporta `--fps`/`--downscale`; el mínimo de la barra es el mínimo válido del sistema. Escala personalizada por juego; elegir un preset la vuelve a la escala por defecto del preset (0.70 / 0.65 / 0.60).
- **Equipo**: modelo, OEM/skin, SoC, RAM, Android, panel (Hz máx. y modos), refresco activo, capacidades (`cmd game`, `atrace gfx`, térmico) y juegos detectados.
- **Backup/rollback**: guarda el valor original la primera vez (settings + estado de Game Space + match-content-frame-rate) y "Restaurar todo" lo devuelve tal cual.
- **Monitor**: FPS (RenderRate), frame pacing (mediana/p95/jank), GPU (carga y frecuencia), térmico, temperaturas CPU/GPU/Skin, PSS del juego, RAM libre y refresco activo; muestreo cada ~10 s (atrace 1 s, igual que el monitor PC); grabación a CSV en `Descargas/WRBoost/wrboost_AAAAMMDD_HHMMSS.csv` (API 29+) con columnas equivalentes a `monitor_wildrift.ps1`.
  - La **grabación** corre en un **servicio en primer plano** (`MonitorService`, notificación "WR Boost · Grabando monitor"): sigue muestreando con el juego en primer plano y escribe cada fila al archivo pendiente interno; al detener publica el CSV en Descargas. Si el proceso igual muere (p. ej. `force-stop`), al reabrir la app publica automáticamente la grabación pendiente en Descargas y avisa cuántas muestras recuperó.
- **BootReceiver**: al reiniciar re-aplica el último perfil si Shizuku ya está activo (normalmente Shizuku arranca después, así que suele requerir abrir la app y tocar Re-aplicar).
- **ES/EN** (`res/values/strings.xml` español por defecto, `res/values-en/strings.xml` inglés).

Pendiente: acciones específicas Xiaomi/Samsung, validar camino genérico en Android sin Oplus, y prueba del monitor/FPS con una partida real.

## Estructura
```
game_optimizer/
├─ DISENO.md            documento de diseño
├─ README.md            este archivo
├─ WRBoost.apk          APK debug compilada
├─ app/src/main/java/com/martin/wrboost/
│   ├─ Sh.java           shell vía Shizuku (newProcess como UID shell)
│   ├─ DeviceProfile.java detección de equipo y capacidades
│   ├─ Juegos.java       lista de juegos instalados
│   ├─ Cat.java          catálogo de checks, aplicar, backup y restaurar
│   └─ MainActivity.java UI (3 pestañas) + permisos Shizuku
├─ app/src/main/res/values/strings.xml     español
├─ app/src/main/res/values-en/strings.xml  inglés
└─ app/build/outputs/apk/debug/app-debug.apk
```

## Compilar
Requiere JDK 17, Android SDK 36 y Gradle 8.11.1 (en esta PC están en `%TEMP%\opencode\android-build`):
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

## Uso
1. En la tablet: activar Depuración inalámbrica, abrir Shizuku → Iniciar.
2. Abrir **WR Boost** → aceptar el permiso de Shizuku (una vez).
3. Pestaña **Juegos**: elegir juego y preset.
4. Pestaña **Estado**: **Re-aplicar perfil**. **Restaurar todo** vuelve a los valores originales.

Notas:
- En OxygenOS 16 Shizuku necesita "Disable permission monitoring" activo en Opciones de desarrollador (oculto en español; se ve poniendo la app Ajustes en inglés).
- En equipos sin `cmd game` con intervenciones (fps/downscale), los FPS/gráficos se ajustan dentro del juego; la app aplica solo lo del sistema.

## Licencia

MIT — ver [`LICENSE`](LICENSE). Copyright (c) 2026 Martín Vallejos (MVFDevs).

La app se distribuye "tal cual", sin garantía; usala bajo tu responsabilidad (modifica ajustes del sistema mediante Shizuku/ADB y es reversible con "Restaurar todo").
