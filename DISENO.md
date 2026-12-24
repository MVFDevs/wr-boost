# Diseño — App general de optimización de juegos por Shizuku (Android, sin root)

> **Documento histórico (diseño v0.1):** la app actual (v0.2.x) incluye wizard inicial, debloat manual reversible, actualizaciones desde GitHub, cinco pestañas y firma de release estable. Ver `README.md` y `CHANGELOG.md`.

**Versión:** 0.1 (diseño, sin código todavía)  
**Fecha:** 2026-12-18  
**Referencia probada:** OnePlus Pad OPD2203 (Dimensity 9000, 8 GB RAM, OxygenOS 16 / Android 16) con Wild Rift.  
**Base reutilizable:** `oneplus_pad/app_perfil/` (Perfil Wild Rift: Shizuku + shell + dashboard en vivo).

---

## 1. Objetivo

Una APK ("ADB de bolsillo") que:

1. **Detecte** el dispositivo y lo que realmente soporta (OEM, SoC, RAM, panel, `cmd game`, Game Space, térmico).
2. **Muestre el estado en tiempo real** de la configuración de rendimiento y del juego.
3. **Ofrezca solo lo que el equipo soporta**, con presets recomendados (Estable 60 / Fluido 90 / Máximo 120) y perfiles por juego.
4. **Aplique cambios reversibles** (con backup + rollback + verificación) vía **Shizuku** (UID shell), sin root.
5. **Mida** FPS, frame pacing, temperatura, GPU/CPU, RAM y refresco durante la partida.

### No objetivos (v1)
- No root, no bootloader, no particiones.
- No tocar governors del kernel ni límites térmicos (imposible sin root).
- No debloat automático (después se implementó debloat manual y reversible en v0.2.0; ver `README.md`).
- No Play Store (las apps que usan Shizuku/ADB se distribuyen por APK sideload).
- No telemetría ni red: la app funciona 100 % offline.

---

## 2. Principios y reglas duras

1. **Detectar antes de ofrecer**: una acción que no se puede leer/verificar en el dispositivo no aparece (o aparece explicando por qué no aplica en ese OEM).
2. **Todo reversible**: antes de escribir se guarda el valor original; botón "Restaurar todo" y restauración por acción.
3. **Aplicar → verificar → informar**: cada acción tiene comando de lectura, aplicación y verificación; la UI muestra OK/FALLA por acción.
4. **Idempotente**: si ya está aplicado, no reescribe ni duplica backups.
5. **Allowlist, no shell libre**: el usuario nunca escribe comandos; la app solo ejecuta comandos definidos en el catálogo. (Modo experto opcional, fuera de v1.)
6. **Debloat solo como sugerencia**: lista curada por OEM, con riesgo y "cómo restaurar"; nunca se aplica solo. Lista negra de paquetes críticos hard-codeada.
7. **Degradación elegante**: OEM desconocido ⇒ solo acciones genéricas seguras + explicación.
8. **Sin secretos**: registro local de cada cambio (fecha, acción, antes/después, resultado).

---

## 3. Arquitectura

App Android en **Java puro** (sin AndroidX salvo lo que arrastra Shizuku), 1 módulo Gradle, `minSdk 26`, `targetSdk 36`. Dependencias: `dev.rikka.shizuku:api/provider/aidl:13.1.5` (ya comprobadas en `app_perfil`). Persistencia: `SharedPreferences` + JSON en almacenamiento privado.

```
com.martin.gameboost
├─ core/
│   ├─ ShizukuShell        (bootstrap permiso, ejecución sh, newProcess, timeout)
│   ├─ DeviceProfiler      (recolecta DeviceProfile y capacidades)
│   ├─ Capability          (enum: SHIZUKU, SETTINGS_SYSTEM, CMD_GAME, CMD_GAME_INTERVENTIONS,
│   │                       GAME_SPACE, DISPLAY_MODES, MATCH_CONTENT_RATE, PERFORMANCE_MODE,
│   │                       THERMAL, ATRACE_GFX, SURFACEFLINGER_LATENCY)
│   └─ Oem                 (enum: OPLUS, XIAOMI, SAMSUNG, GOOGLE, MOTOROLA, OTRO)
├─ actions/
│   ├─ Accion              (id, titulo, descripcion, riesgo, requiere, leer, aplicar, verificar, rollback, ambito)
│   ├─ CatalogoAcciones    (acciones genéricas + extensiones por OEM)
│   ├─ Ejecutor            (plan → confirmar → aplicar → verificar → log)
│   └─ BackupStore         (valores originales y restauración)
├─ profile/
│   ├─ PresetEngine        (tier del equipo + panel + presets)
│   ├─ PerfilJuego         (por paquete: preset, ajustes concretos, activo/inactivo)
│   └─ PerfilStore
├─ monitor/
│   ├─ MetricsSampler      (cada 1–10 s: FPS, frame pacing, temp, GPU, RAM, Hz)
│   ├─ FpsProbe            (atrace → SurfaceFlinger --latency → gfxinfo → contador manual)
│   └─ CsvLogger
├─ ui/
│   ├─ MainActivity        (Estado en vivo + botón Re-aplicar + resultado por acción)
│   ├─ AnalisisActivity    (DeviceProfile + capacidades detectadas)
│   ├─ JuegosActivity      (juegos instalados, perfil por juego, presets)
│   ├─ MonitorActivity     (métricas en vivo, iniciar/detener, exportar CSV)
│   └─ AjustesActivity     (backup/restaurar, guía Shizuku por OEM, acerca de)
├─ boot/BootReceiver       (re-aplica ajustes de sistema del perfil activo si Shizuku está)
└─ service/ (opcional Fase 2: muestreo con pantalla encendida mientras hay juego en primer plano)
```

### Modelo de datos (conceptual)

```json
// DeviceProfile
{
  "oem": "OPLUS", "skin": "OxygenOS 16", "model": "OPD2203", "soc": "Dimensity 9000",
  "android": 16, "sdk": 36, "ramMb": 7858, "panelMaxHz": 144,
  "modes": [{"id":1,"w":2000,"h":2800,"hz":120}, {"id":2,...}],
  "capacidades": ["SHIZUKU","SETTINGS_SYSTEM","CMD_GAME","CMD_GAME_INTERVENTIONS",
                  "GAME_SPACE","DISPLAY_MODES","MATCH_CONTENT_RATE","PERFORMANCE_MODE",
                  "THERMAL","ATRACE_GFX"]
}
```

```json
// Accion
{
  "id": "refresco.min_peak", "titulo": "Refresco UI 120 Hz",
  "requiere": ["SETTINGS_SYSTEM"], "riesgo": "bajo",
  "leer": "settings get system min_refresh_rate; settings get system peak_refresh_rate",
  "aplicar": "settings put system min_refresh_rate 120.0; settings put system peak_refresh_rate 120.0",
  "verificar": "min|peak ≈ 120 (±0.5)",
  "rollback": "restaurar valores guardados (o 'settings delete system ...')",
  "ambito": "sistema_siempre"
}
```

---

## 4. Detección automática (DeviceProfiler)

Solo lectura. En una pasada (~1–2 s) vía Shizuku + APIs Android:

| Dato | Fuente |
|---|---|
| Fabricante/modelo/SoC/Android/SDK/ABI | `getprop ro.product.manufacturer`, `ro.product.model`, `ro.soc.model`/`ro.board.platform`, `ro.build.version.release/sdk`, `ro.product.cpu.abi` |
| RAM total | `ActivityManager.MemoryInfo.totalMem` o `/proc/meminfo` |
| OEM/skin | `pm list packages` + props: Oplus (`com.oplus.games`, `ro.build.version.oplusrom`, `ro.oxygen.version`), Xiaomi (`com.miui.securitycenter`, `ro.mi.os.version.name`), Samsung (`ro.build.version.oneui`, `com.samsung.android.game.gamehome`), Google (`ro.product.brand=google`), etc. |
| Modos de pantalla y Hz | `dumpsys display` (`mSupportedModesByDisplay`, `mActiveModeId`, `mActiveRenderFrameRate`) |
| Settings de refresco | `settings get system min_refresh_rate/peak_refresh_rate`, `cmd display get-user-preferred-display-mode`, `cmd display get-match-content-frame-rate-pref` |
| `cmd game` | `cmd game help` / `cmd game list-modes <pkg>` / `cmd game list-configs <pkg>`; extensiones `cmd game ext ...` solo Oplus |
| Game Space / booster OEM | paquetes conocidos + ajustes (ej. `high_performance_mode_on`, `assistant_space_enable`, switches `oplus.game.assistant.*`) |
| Térmico | `dumpsys thermalservice`, `dumpsys battery` (`temperature`, `level`) |
| Juegos instalados | `PackageManager` (`CATEGORY_GAME`) + `cmd game ext game_list` (Oplus) |
| Fuentes de FPS | `atrace -t 1 gfx` (tags RenderRate/QueuedBuffer/gpu_3d_loading/gpu_freq), `dumpsys SurfaceFlinger --list`, `dumpsys SurfaceFlinger --latency <capa>` |
| Estado Shizuku | API (`pingBinder`, `checkSelfPermission`, versión) + guía por OEM si falta |

**Regla**: cada capacidad se marca true/false según una prueba real (no por modelo). Ej.: `CMD_GAME_INTERVENTIONS` solo si `cmd game set --fps ...` devuelve éxito o `list-configs` responde con formato esperado.

---

## 5. Catálogo de acciones

Riesgo: 🟢 bajo (reversible, sin efectos laterales), 🟡 medio (afecta batería/otros usos), 🔴 alto (solo sugerencia manual).

### 5.1 Genéricas (cualquier Android con Shizuku)

| id | Acción | Requiere | Riesgo | Notas / verificación |
|---|---|---|---|---|
| `red.wifi_scan_off` | Desactivar escaneo Wi-Fi/BT en segundo plano | SETTINGS_GLOBAL | 🟢 | `wifi_scan_always_enabled=0`, `ble_scan_always_enabled=0`, `wifi_scan_throttle_enabled=1`; verificar lectura |
| `red.mobile_data_always_off` | Mobile data always active = 0 | SETTINGS_GLOBAL | 🟢 | en tablets sin SIM |
| `anim.escalas_05` | Animaciones a 0,5x | SETTINGS_GLOBAL | 🟢 | `window/transition/animator_duration_scale` |
| `fondo.limpiar_apps` | Cerrar apps pesadas en segundo plano | SHIZUKU + allowlist | 🟢 | candidatas de `dumpsys meminfo`/`cpuinfo` (top PSS/CPU, excluye sistema, launcher, IME, radios, juego, Shizuku, app); el usuario elige cuáles; `am force-stop`; verificar que ya no figuran en procesos |
| `display.preferred_mode` | Fijar modo de panel preferido (WxH@Hz) | DISPLAY_MODES | 🟡 | `cmd display set-user-preferred-display-mode W H HZ 0`; rollback `clear-user-preferred-display-mode`; verificar con `dumpsys display` |
| `display.match_content_rate` | Coincidir refresco con contenido del juego | MATCH_CONTENT_RATE | 🟢 | `cmd display set-match-content-frame-rate-pref 1`; verificar `get-...` |
| `refresco.min_peak` | Min/peak refresh rate del sistema | SETTINGS_SYSTEM | 🟡 | `min_refresh_rate`, `peak_refresh_rate`; rollback a valores guardados |
| `dnd.juego` | No molestar durante partida | acceso DND (Settings) | 🟡 | requiere permiso de política de notificaciones; opcional en v1 (se puede posponer) |

### 5.2 Por OEM — Oplus (OnePlus/OPPO/realme, OxygenOS/ColorOS) — verificado en OPD2203

| id | Acción | Riesgo | Comando / notas |
|---|---|---|---|
| `oplus.game.interventions` | Wild Rift/juego: fps override + downscale | 🟢 | `cmd game set --fps <60|90> --downscale <0.55–0.9> <pkg>` |
| `oplus.game.mode_custom` | Seleccionar modo custom del juego | 🟢 | `cmd game mode custom <pkg>`; **se resetea a `standard` al reiniciar** |
| `oplus.game.assistant.esports_net` | Optimización de red para esports | 🟢 | `settings put global oplus.game.assistant.esports_network_enhancement_switch 1` |
| `oplus.assistant.shelf_off` | Desactivar Shelf/Assistant Space | 🟢 | `settings put global assistant_space_enable 0` |
| `oplus.high_performance` | Modo alto rendimiento | 🟡 | `settings put system high_performance_mode_on 1` |
| `oplus.privacy_reminder` | Aviso de Shizuku "permisos ADB limitados" | — | guía: activar **Disable permission monitoring** en Opciones de desarrollador (oculto en español; se muestra con la app Ajustes en inglés) |
| `oplus.debloat.sugerencias` | Lista curada de 48 paquetes | 🔴 | Solo sugerencia por categoría (telemetría/tienda/Google no usado); `pm disable-user`; restaurar `pm enable`; nunca automático; lista negra de críticos |

### 5.3 Otros OEM (Fase 3, solo con dispositivo para probar)

- **Xiaomi/HyperOS**: `com.miui.securitycenter`/Game Turbo; requiere "USB debugging (Security settings)" para Shizuku. Acciones concretas a validar en hardware real.
- **Samsung/One UI**: Game Booster (`com.samsung.android.game.gamehome`), perfiles de rendimiento; claves de settings a validar.
- **Google/Pixel**: sin Game Space; solo acciones genéricas + GameManager estándar si existe.
- **Motorola/Sony/Otros AOSP**: genéricas; `cmd game` estándar si está disponible.

**Importante**: no se escriben claves de OEM desconocido “por si acaso”; se listan como no soportadas hasta verificarlas en un equipo real.

### 5.4 Lista negra de paquetes (nunca tocar)

`com.android.systemui`, launcher del OEM, `com.android.settings`, `com.android.permissioncontroller`, `com.google.android.gms` (y `:persistent`), `com.android.providers.*`, `com.android.phone`, `com.android.bluetooth`, `com.android.wifi*`, `com.android.inputmethod*`/IME activo, `com.oplus.wirelesssettings`, `com.oplus.safecenter`, `com.oplus.securitypermission`, `moe.shizuku.privileged.api`, app propia, juego objetivo, tiendas solo si el usuario lo pide explícitamente.

---

## 6. Recomendador (presets y perfiles por juego)

### Tier del dispositivo
- **A**: RAM ≥ 8 GB + SoC gama alta + panel ≥ 120 Hz.
- **B**: RAM 6–8 GB o SoC media-alta + panel 90/120 Hz.
- **C**: RAM ≤ 6 GB o panel 60 Hz.

### Presets (puntos de partida, siempre validados con el monitor)
| Preset | Objetivo | Juego (ej. Wild Rift) | Sistema/Oplus |
|---|---|---|---|
| **Estable 60** | 60 fps estables, menos calor | FPS 60, Gráficos Bajos, Resolución Muy Alta, Efectos Bajos, Post Off, AA Off | `fps=60 downscale=0.7 custom`, min/peak 120 (UI), match content on, shelf off, esports net on, alto rendimiento |
| **Fluido 90** | 90 fps (si panel ≥ 90) | FPS 90, Resolución Media/Alta, Gráficos Bajos, Efectos Bajos, Post Off | `fps=90 downscale=0.65 custom`, min/peak 90 o 120 UI, match content on |
| **Máximo 120** | 120 fps (solo tier A y panel ≥ 120) | FPS 120, Resolución Media, Gráficos Bajos, efectos mínimos | `fps=120 downscale=0.55–0.6`, aviso de temperatura |

- En dispositivos sin `CMD_GAME_INTERVENTIONS`: el preset solo aplica lo de sistema y muestra los ajustes que el usuario debe poner a mano en el juego (como hoy).
- **Por juego**: el usuario elige un juego instalado → preset → ajustes; se guarda `PerfilJuego`. El monitor mide y sugiere bajar/sube (reglas: GPU > 85–90 % o thermal ≥ 2 frecuente ⇒ bajar; GPU < 60 % y thermal ≤ 1 ⇒ subir resolución/AA).
- Aviso claro: el preset es un punto de partida; la recomendación final sale de medir una partida real.

---

## 7. Monitor en vivo

| Métrica | Fuente (vía Shizuku) | Frecuencia |
|---|---|---|
| FPS render | `atrace -t 1 gfx` → `RenderRate` (probado en MediaTek/Oplus); si no hay, `QueuedBuffer` agrupado; si no, `dumpsys SurfaceFlinger --latency <capa>`; si no, `dumpsys gfxinfo <pkg>` | 1–2 s |
| Frame pacing | deltas de `QueuedBuffer` o `--latency` (mediana, p95, % > 1,5× presupuesto) | 1–2 s |
| GPU | `gpu_3d_loading`, `gpu_freq` (tags MediaTek); en otros, `dumpsys gpu` si aporta | 1–2 s |
| Temperatura/térmico | `dumpsys thermalservice` (status + CPU/GPU/SKIN), `dumpsys battery` | 5–10 s |
| RAM / swap / PSS del juego | `dumpsys meminfo` | 5–10 s |
| Refresco activo | `dumpsys display` (`mActiveModeId`, `mActiveRenderFrameRate`) | 5–10 s |
| Red | `cmd wifi status`, ping (opcional) | 10 s |

- Muestreo en segundo plano solo mientras la pantalla está encendida y la app está en primer plano o con servicio en primer plano (Fase 2).
- Exportar CSV (mismo formato que `monitor_wildrift.ps1` para reutilizar análisis).
- **Limitación**: en algunos OEM/Android 14+ `atrace`/`SurfaceFlinger --latency` pueden estar restringidos; si ninguna fuente automática funciona, la app lo dice y ofrece el contador del juego como referencia manual (no inventa FPS).

---

## 8. UI/UX (4 pantallas)

1. **Estado** (inicio): semáforo de checks (como `Perfil Wild Rift`), botón **Re-aplicar perfil**, tarjeta de Shizuku (conectado / permisos limitados / guía), resultado por acción tras aplicar.
2. **Analizar**: perfil del dispositivo + capacidades detectadas (tabla), con explicación de lo no soportado.
3. **Juegos**: lista de juegos instalados; por juego: preset recomendado, acciones disponibles, toggle activo; botón "Aplicar y probar" que abre el flujo con el monitor.
4. **Monitor**: métricas en vivo, iniciar/detener, exportar CSV, veredicto (estable/caliente/caídas).
5. **Ajustes**: backup/rollback ("Restaurar todo"), guía Shizuku por OEM, log de cambios, créditos/licencia.

Estilo: mismo look oscuro de `Perfil Wild Rift`, en español (y textos preparados para i18n inglés).

---

## 9. Seguridad y ética

- Solo comandos del catálogo (sin entrada libre de shell en v1).
- Backup antes de escribir; si no se puede leer el valor original, no se aplica (salvo acciones marcadas como seguras y conocidas).
- Confirmación con resumen de cambios antes de aplicar en lote y en debloat.
- Sin permisos de red, sin analytics, sin cuentas.
- Shizuku es la única superficie privilegiada; la app pide permiso y muestra su estado; nunca intenta elevar privilegios ni saltar restricciones del OEM.
- Log de cambios local borrable.

---

## 10. Plan de pruebas

### Matriz de dispositivos
| Prioridad | Dispositivo | Uso |
|---|---|---|
| 1 | OnePlus Pad OPD2203 (OxygenOS 16) | Referencia: todas las acciones Oplus + regresión |
| 2 | Otros Android que tenga el usuario | Genéricas + detección; validar que no ofrece acciones Oplus |
| 3 | Emulador AOSP (opcional, si se instala) | Caminos sin capacidades/errores |

### Casos de prueba (por release)
1. Shizuku no instalado / no activo / sin permiso ⇒ app usable en solo lectura, guía clara.
2. Shizuku activo con permisos limitados (OEM) ⇒ detecta y muestra guía.
3. Detección: perfil y capacidades correctas en cada dispositivo de la matriz.
4. Lectura en vivo: valores coinciden con `adb shell` (min/peak, modo, shelf, esports, alto rendimiento, térmico, batería, RAM).
5. Aplicar acción individual → estado cambia a OK y verificación externa por ADB coincide.
6. Idempotencia: re-aplicar no duplica backups ni falla.
7. Rollback por acción y "Restaurar todo" → valores originales restaurados (verificado por ADB).
8. Re-aplicar tras reinicio: estado en rojo → botón → todo OK (sin PC).
9. Acción no soportada en el dispositivo ⇒ no aparece o aparece deshabilitada con motivo.
10. Shizuku muere a mitad de operación ⇒ error controlado, sin cambios parciales inconsistentes.
11. Debloat: sugerencias no críticas, confirmación, restauración; nunca permite críticos.
12. Monitor: partida real en Wild Rift (OnePlus Pad) → FPS medio/1 % low/temps coherentes con el monitor PC de referencia; CSV exportable.
13. Batería/consumo: app en reposo no mantiene servicios ni wakeups.
14. Seguridad: manifest sin permisos peligrosos innecesarios (solo los de Shizuku + BOOT_COMPLETED + QUERY? no usar QUERY_ALL_PACKAGES; usar PackageManager queries implícitas), sin tráfico de red.

### Criterios de aceptación
- Todas las acciones aplicadas se revierten al 100 % con "Restaurar todo".
- La detección no muestra acciones no soportadas en ningún dispositivo de la matriz.
- El monitor reproduce (±2 fps) las mediciones del script PC en la tablet de referencia.

---

## 11. Roadmap

- **Fase 0 — Núcleo en la tablet (1–2 iteraciones)**: `ShizukuShell`, `DeviceProfiler`, catálogo genérico + Oplus, backup/rollback, pantalla Estado + Analizar. Reutiliza `Perfil Wild Rift` como primer perfil.
- **Fase 1 — Presets y juegos**: selección de juegos instalados, presets por tier, perfiles por juego, BootReceiver, guía Shizuku por OEM.
- **Fase 2 — Monitor**: FPS/frame pacing/temps/RAM en vivo, CSV, veredicto y sugerencias post-partida.
- **Fase 3 — Multi-OEM**: acciones específicas Xiaomi/Samsung/Pixel validadas en hardware real; resto queda en genéricas.

### Herramientas de compilación
Ya instaladas/portables en `%TEMP%\opencode\android-build` (JDK 17, Android SDK 36, Gradle 8.11.1) + JDK 17 instalado por winget. Compilar: `gradle.bat -p <proyecto> assembleDebug`. Fuente en el workspace (`oneplus_pad/app_perfil` como referencia; nuevo proyecto p. ej. `game_optimizer/app/`).

---

## 12. Decisiones abiertas / preguntas

1. Nombre y package de la app (p. ej. `com.martin.gameboost` o similar).
2. ¿Absorbe a `Perfil Wild Rift` (un solo proyecto) o queda como app aparte? (Recomendado: proyecto nuevo y migrar los ajustes de Wild Rift como preset; `app_perfil` queda como respaldo).
3. ¿Qué otros dispositivos Android hay para probar (marca/modelo/versión)?
4. Idioma inicial español; ¿preparar inglés desde el inicio?
5. ¿Distribución solo local/sideload o publicar código (GitHub) más adelante?

---

## 13. Riesgos conocidos

- **Fragmentación OEM**: Xiaomi/Samsung/One UI requieren toggles y claves distintas; hasta validarlos, solo acciones genéricas.
- **Shizuku tras reinicio**: hay que activar Depuración inalámbrica y reiniciar Shizuku a mano en cada reinicio; el BOOT_COMPLETED solo aplica si Shizuku ya está activo.
- **"Disable permission monitoring"** en Oplus puede aumentar consumo en segundo plano; se pide solo si hace falta.
- **Debloat**: aunque sea manual, una elección equivocada puede romper funciones; mitigado con categorías, riesgo visible, lista negra y rollback.
- **FPS automáticos**: en algunos equipos/versiones las fuentes de FPS por shell pueden no estar disponibles; la app debe declararlo y nunca inventar métricas.
