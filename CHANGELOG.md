# Changelog

Todos los cambios relevantes de **WR Boost** se documentan en este archivo.  
Formato basado en [Keep a Changelog](https://keepachangelog.com/es-ES/1.1.0/) y versionado [SemVer](https://semver.org/lang/es/).

## [0.1.2] - 2026-12-19

### Added
- Spinner de carga (aparece si la acción tarda más de 1 s) en las acciones que usan Shizuku: aplicar perfil, aplicar recomendación, restaurar todo, activar/desactivar No molestar y cerrar apps de fondo.
- Aviso al detener la grabación del monitor indicando ir a la pestaña **Análisis** para ver el resumen y las recomendaciones.
- `CHANGELOG.md` para registrar los cambios de cada versión.
- **Swap/memoria en el monitor**: nuevas métricas en vivo y en el CSV (`swap_used_mb`, `zram_phys_mb`, `game_swap_mb` = TOTAL SWAP PSS de Wild Rift, `mem_avail_mb`, `kswapd_pct`) y filas "Swap (sistema · juego)", "Memoria disponible" y "kswapd (presión de memoria)".
- **Análisis**: muestra swap/memoria y agrega una recomendación de presión de memoria (swap del juego ≥ 300 MB, kswapd ≥ 5 % o memoria disponible < 600 MB) con acciones: botón directo **Cerrar apps de fondo**, reiniciar antes de jugar y bajar gráficos/efectos si persiste.

## [0.1.1] - 2026-12-19

### Added
- Pestaña **Análisis**: lee la última grabación del monitor (FPS medio/mínimo, jank, GPU, térmico, temperaturas, RAM) y recomienda ajustes concretos (bajar/subir preset, bajar/subir escalado, cerrar apps de fondo) con botón **Aplicar recomendación**.
- Monitor con **grabación en segundo plano** (servicio en primer plano con notificación fija), guardado incremental por muestra y **recuperación automática** del CSV pendiente si el proceso muere.
- La app queda enfocada **solo en Wild Rift** (`com.riotgames.league.wildrift`); ya no lista otros juegos instalados.
- Botón **Cerrar apps de fondo** con diálogo de carga y modal **Apps en segundo plano** con selección múltiple.
- Aviso **"Cambios sin aplicar"** y botón **Aplicar ahora** en la pestaña Juegos al mover la barra de escala o cambiar de preset.
- Validación real de capacidades y aviso inicial **"Qué se puede hacer en este equipo"** (se puede / no disponible) según el dispositivo.
- Barra de **escalado de resolución** limitada a los valores válidos de `cmd game help` (0,30–0,90 en pasos de 0,05).
- Licencia MIT y README generalizado para cualquier Android.

### Fixed
- `Restaurar todo` ahora también restaura `match-content-frame-rate`.
- Se ocultan las filas no soportadas (match-content-rate y, en Android < 11, refresco del sistema).
- `mobile_data_always_active` con valor `null` se interpreta como desactivado.
- Crash `RejectedExecutionException` si se cerraba la actividad durante la carga inicial.

## [0.1.0] - 2026-12-18

### Added
- Versión inicial pública: estado en vivo, detección de equipo/capacidades, presets **Estable 60 / Fluido 90 / Máximo 120**, backup y restaurar, cierre de apps de fondo, No molestar (DND), extras Oplus y monitor de FPS/frame pacing/GPU/temperaturas/RAM con exportación CSV.
