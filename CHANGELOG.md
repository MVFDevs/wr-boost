# Changelog

Todos los cambios relevantes de **WR Boost** se documentan en este archivo.  
Formato basado en [Keep a Changelog](https://keepachangelog.com/es-ES/1.1.0/) y versionado [SemVer](https://semver.org/lang/es/).

## [0.7.1] - 2026-12-27

### Changed
- **Spinner en el widget "Optimizar Wild Rift"**: mientras trabaja, el icono se reemplaza por un spinner indeterminado cian y el subtítulo muestra "Optimizando…" (como el widget del ventilador de RedMagic); al terminar vuelve el icono con el resultado. Se mantiene el toast y el aviso si Shizuku no está activo o falta un perfil aplicado.
- Pruebas unitarias: 25 en verde.

## [0.7.0] - 2026-12-27

### Added
- **Widget "Optimizar Wild Rift"** (3×1, un toque): reaplica el último perfil aplicado y cierra las apps de fondo usando Shizuku desde el propio widget. Muestra el progreso y el resultado en el subtítulo del widget (y un toast) si falta Shizuku, si no hay perfil aplicado o si falla algún paso. Espera brevemente a que Shizuku entregue el binder cuando el proceso se inicia desde el widget; en OPlus también arranca `PerfilService` si aplica. Se agrega desde el selector de widgets del launcher.
- Pruebas unitarias: 25 en verde.

## [0.6.1] - 2026-12-27

### Fixed
- **Detección de Wild Rift sin Shizuku activo**: al abrir la app con Shizuku desconectado no se cargaba la lista de juegos y se mostraba "no está instalado en este equipo" aunque Wild Rift sí estuviera instalado. Ahora el perfil del equipo y los juegos se cargan al mostrar la pantalla principal también sin Shizuku; al conectarse Shizuku se recargan las capacidades shell.
- Pruebas unitarias: 25 en verde.

## [0.6.0] - 2026-12-27

### Changed
- **Replanteo de estructura a 3 destinos** (unslop):
  - **Optimizar**: nueva pantalla principal que fusiona Estado y Juegos. Tarjeta de perfil con preset/juego, punto de estado y botón único (*Aplicar cambios* / *Re-aplicar perfil*); acciones (cerrar apps, No molestar, restaurar); lista de presets en una sola tarjeta con filas y punto de selección; escala de resolución integrada; y checks de estado debajo. Se elimina la tarjeta grande de logo en la pantalla diaria, el aviso duplicado de cambios pendientes y el botón *Aplicar ahora* duplicado.
  - **Monitor**: destino único con sub-pestañas **En vivo** y **Análisis**; *Ir a Monitor* desde Análisis lleva a la vista en vivo. El análisis se refresca al detenerse una grabación si está visible.
  - **Equipo**: sin cambios funcionales (datos, herramientas, mantenimiento y reinicio).
  - Navegación superior con 3 destinos; wizard de 4 pasos con un único botón final (*Empezar a optimizar*).
- Reemplazo de `EstadoPage` + `JuegosPage` por `OptimizarPage`; `MainActivity` mantiene el rol de coordinador con `monitorSub` para las sub-vistas de Monitor. Copys y recursos sin uso eliminados.
- **Lista de perfiles**: selección como banda redondeada inscrita en la tarjeta (radio 8 sobre tarjeta de 14 con padding 6) y sin líneas divisorias que corten el redondeo.
- **Actualización de estado sin parpadeo**: cambiar de preset o mover la escala ya no limpia la tabla de estado; las filas se actualizan en sitio y solo se toca icono, color, texto o visibilidad cuando cambian.
- **Estado consciente del OEM y capacidades**: las filas Oplus (*Shelf*, *Red esports*, *Modo alto rendimiento*) solo se generan en equipos OPLUS (OnePlus/OPPO/realme), y la lectura shell ya no consulta ajustes Oplus en otras marcas ni `match content`, `cmd game` o refresco cuando el equipo no los soporta.
- Pruebas unitarias: 25 en verde (lectura por OEM/capacidades).

## [0.5.3] - 2026-12-27

### Changed
- **Pulido visual (unslop)** manteniendo marca y estructura:
  - Botones primarios en blanco roto con texto oscuro; el cian de marca queda para selección, estado y cifras clave. Pestañas y tarjetas seleccionadas usan salto de superficie neutro + hairline (sin bordes azulados).
  - Títulos de sección en sentence case sin mayúsculas espaciadas; peso medio (`sans-serif-medium`) en títulos, botones y valores en lugar de negrita; números con cifras tabulares (`tnum`).
  - Iconos de check/close/chevron unificados a trazo 1.8; el diálogo de "Qué se puede hacer" usa filas con iconos vectoriales en vez de glifos ✓/✗ en texto; chevron de la fila destructiva en gris.
  - Espaciado en rejilla de 4dp (tarjetas 16dp, filas 12dp, botones radio 10dp, secciones 24/8).
  - Copy: títulos de sección en sentence case, sin exclamaciones ("Todo listo" / "All set"), sin punto final en avisos cortos; título del wizard "Optimiza Wild Rift sin root".

## [0.5.2] - 2026-12-27

### Added
- **Descripciones bajo cada fila de Estado, Monitor y Análisis** (ES/EN): una línea breve explica qué mide o controla cada valor (p. ej. *kswapd*: "Proceso que libera RAM comprimiendo memoria; alto indica falta de RAM", *PSS del juego*, *Frame pacing*, *Red esports*, *Modo custom*, etc.). Las filas ahora muestran título + descripción a la izquierda y el valor a la derecha; los textos de estado siguen actualizándose igual.

## [0.5.1] - 2026-12-27

### Changed
- **Refactor interno en componentes sin cambios de comportamiento**: `MainActivity` pasó de ~2620 a ~1130 líneas y queda como coordinador (ciclo de vida, Shizuku, aplicar/restaurar, debloat, permisos). La UI y la lógica de pantalla se dividieron en clases con su propio estado y un `Listener`:
  - `Ui`: paleta, botones, tarjetas, filas, iconos y formateo compartido.
  - `EstadoPage`: tarjeta de perfil, acciones y checks en vivo.
  - `JuegosPage`: juego, presets, barra de escala y aviso de aplicar.
  - `EquipoPage`: datos, herramientas, mantenimiento y diálogos de diagnóstico/Acerca de/licencias.
  - `MonitorPage`: vista de métricas + grabación en segundo plano, permisos de notificación y muestreo.
  - `AnalisisPage`: estado vacío, resumen y recomendaciones aplicables.
  - `WizardPage`: wizard inicial y modal de Shizuku.
  - `Updater`: consulta de releases, descarga y `PackageInstaller` (compartido con el instalador de Shizuku).
- Mismos textos, preferencias, ids y flujos; 23 pruebas JUnit en verde.

## [0.5.0] - 2026-12-27

### Changed
- **Renovación visual**: paleta oscura con acento cian de la marca (`#4AC5F2`), superficies con borde sutil, botones primarios/tonales/peligro con ripple y estados pressed, pestañas segmentadas con indicador cian, iconos vectoriales propios para estados (check/cross/punto) y chevron, tipografía y espaciado unificados, y contenido centrado con ancho máximo en pantallas grandes. Se agregan insets de barras del sistema (targetSdk 36 edge-to-edge) para que el contenido no quede bajo la barra de estado.
- **Inicio (Estado)**: tarjeta de perfil con preset/juego actual y estado (*Perfil aplicado* / *Cambios sin aplicar*); el botón principal ahora dice **Aplicar cambios** cuando el perfil aún no se aplicó y **Re-aplicar perfil** cuando ya está aplicado. *Restaurar todo* solo aparece si hay backups o perfil aplicado.
- **Equipo**: opciones agrupadas en tarjetas de lista con subtítulos y chevron: datos del equipo, **Herramientas** (capacidades, debloat, repetir guía) y **Mantenimiento** (buscar actualización, aviso automático como fila con estado Activado/Desactivado, registro de diagnóstico, Acerca de) + acción destructiva separada. *Buscar actualización* y *Reiniciar todo* salen del pie global y pasan a Equipo; sin Shizuku, Equipo explica qué falta en lugar de quedar vacío.
- **Juegos**: tarjetas de preset seleccionables con indicador, aviso de cambios pendientes como banner ámbar y *Aplicar ahora* solo cuando hay cambios pendientes.
- **Análisis**: estado vacío como tarjeta con botón **Ir a Monitor** y secciones de recomendaciones ocultas si no hay grabación.
- **Monitor/Estado/Análisis**: filas en tarjetas con iconos de estado (check/close/punto neutro) en lugar de glifos de texto; estados informativos en gris en vez de ámbar.
- **Wizard**: tarjetas y botones con el mismo estilo; filas de capacidades con iconos vectoriales.
- Textos ES/EN nuevos para las secciones, estados y etiquetas; subtítulo "Perfiles y diagnóstico para Wild Rift".

## [0.4.1] - 2026-12-27

### Added
- **Registro de diagnóstico local** (`Diag`, `files/wrboost.log` con rotación de 256 KB + `.1`): registra aplicar/restaurar (código de salida y stderr de Shizuku), debloat (cuántos y cuáles fallaron), inicio/reaplicación/parada de `PerfilService`, reaplicación tras reinicio, actualizador, instalación de Shizuku y acciones bloqueadas porque Shizuku no está listo. En **Equipo → Registro de diagnóstico** se puede ver, copiar o borrar; nunca sale del dispositivo.

### Changed
- `Sh.exec()` captura hasta 4 KB de stderr y lo devuelve en `Result.err` para los diagnósticos.
- Pruebas unitarias: 23 en total (nuevas para la rotación y escritura segura del registro).

## [0.4.0] - 2026-12-27

### Added
- **Instalador de Shizuku incluido**: si Shizuku no está instalado, la guía muestra el botón **Instalar Shizuku** y usa el APK oficial v13.6.0 (`assets/shizuku.apk`, sin modificar ni re-firmar, con verificación de SHA-256 antes de instalar) mediante `PackageInstaller`; al terminar abre Shizuku para activarlo. El permiso de instalar apps desconocidas se recuerda al volver de Ajustes. **Abrir Play Store** queda como alternativa.
- **Licencias de terceros** en Acerca de: atribución *Shizuku © RikkaApps* y texto completo de Apache License 2.0 (`assets/shizuku_LICENSE.txt`).

### Changed
- El estado en vivo se actualiza cada 2 segundos (antes cada 1 s) para reducir procesos shell de Shizuku.
- El APK de release usa R8 (`minifyEnabled true` + `shrinkResources true`).
- `BootReceiver` inicia `PerfilService` tras re-aplicar el perfil al reiniciar en equipos OPLUS con `cmd game` (si el sistema lo permite).
- Pruebas unitarias: 21 en total (nuevas para la copia verificada del APK y para el alcance de `PerfilService`).

## [0.3.4] - 2026-12-27

### Added
- **Perfil activo en OxygenOS/ColorOS** (`PerfilService`): servicio en primer plano (notificación fija *"WR Boost · Perfil activo"*) que, en equipos OPLUS y mientras el perfil esté aplicado, comprueba si Wild Rift está en primer plano y reaplica `cmd game set --fps/--downscale` + `cmd game mode custom` cuando Game Space lo revierte a modo rendimiento (causa de que el juego quedara en ~60 fps y el refresco en 60 Hz). Se inicia al aplicar el perfil o al abrir la app con perfil aplicado y se detiene con **Restaurar todo** o al restaurar.
- Permiso `FOREGROUND_SERVICE_SPECIAL_USE` y servicio `PerfilService` con `foregroundServiceType="specialUse"`.

### Fixed
- **Refresco que no se actualizaba al re-aplicar el mismo perfil**: `min_refresh_rate`/`peak_refresh_rate` ahora pasan por `0.0` antes del valor objetivo para forzar la re-evaluación del modo de pantalla en OxygenOS (antes la pantalla podía quedarse en 120 Hz o 60 Hz con el perfil ya aplicado). Se eliminó `cmd display set-user-preferred-display-mode ... 0`, que en esta ROM era un no-op con `SecurityException` y no se restauraba.
- **Detección de modo custom en Game Space**: las lecturas por shell ahora entrecomillan la sustitución (`echo clave="$(...)"`), evitando que el shell expanda globs como `[standard,custom]` (se convertía en `d`) y que el estado mostrara "no soporta modo custom" u ocultara la fila de configuración del juego.
- Estado: el título de una fila se actualiza si cambia entre evaluaciones (por ejemplo, el modo de juego).

### Changed
- Pruebas unitarias: 19 en total (nuevas para comillas anti-glob, bounce de refresco y comando del servicio de perfil activo).

## [0.3.3] - 2026-12-24

### Fixed
- `MonitorService`: transición detener/iniciar serializada con `stateLock` y `runSeq`/`stopSelfResult` (ya no puede matar una grabación nueva al finalizar la anterior). El CSV pendiente solo se borra si se publicó correctamente; si falla Descargas se intenta la carpeta externa de la app.
- Monitor: frecuencia de refresco activa con respaldo vía `DisplayManager` cuando `dumpsys display` no trae `mActiveRenderFrameRate` (Android 11/OEM).
- El permiso de notificaciones pendiente para iniciar grabación se conserva con `onSaveInstanceState`.
- Avisos de error separados para fallos de comando con Shizuku conectado; el actualizador distingue error de red de release sin el APK esperado.
- `Sh.exec()` consulta el estado del proceso cada 120 ms en vez de 20 ms.
- Se agregó Gradle wrapper (`gradlew`, `gradlew.bat`) y CI/README lo usan.
- Pruebas nuevas para `Monitor.parseStatus/parseTrace`, `Update` y comandos/parseo del debloat (16 pruebas en total).
- Limpieza: string `hz_join` sin uso, README con verificación genérica y nota sobre `BootReceiver`.

## [0.3.2] - 2026-12-24

### Changed
- **Marca propia**: se reemplazaron los logos de Wild Rift/Riot por un emblema y logotipo originales de WR Boost (`wrboost_logo.xml`, `wrboost_glyph.xml`, `docs/wrboost_logo.*`, `docs/wrboost_glyph.*`) y el ícono de launcher usa el emblema nuevo. Se mantiene el aviso de proyecto no oficial y los nombres de Wild Rift solo como referencia descriptiva.
- README: se quitó el aviso de actualización desde v0.1.x (la app es de uso personal).

### Fixed
- Monitor: en Android 13+ la grabación espera a que el usuario responda el permiso de notificaciones antes de iniciar el servicio; si lo niega, avisa y no deja una grabación oculta. (Detectado al probar en la tablet.)

## [0.3.1] - 2026-12-24

### Fixed
- Actualización desde Ajustes de "instalar apps desconocidas": la URL pendiente se guarda en preferencias, así la descarga continúa aunque Android recree la Activity al volver.
- README: nota sobre Google Play Protect al actualizar (tocar **Analizar app** y luego **Instalar** si aparece el aviso).

## [0.3.0] - 2026-12-24

### Added
- **Acerca de WR Boost** en Equipo: aviso de proyecto no oficial (sin afiliación con Riot Games ni fabricantes), licencia MIT, versión instalada y enlaces al repositorio y a Shizuku.
- Interruptor **Aviso automático de actualizaciones** en Equipo; el botón **Buscar actualización** sigue disponible aunque se desactive.
- Aviso de proyecto no oficial en la introducción del wizard.
- CI de GitHub Actions (`.github/workflows/android.yml`) que ejecuta pruebas unitarias y build debug en push/PR.
- README con badge de CI, notas de actualización desde v0.1.x y verificación de descargas por SHA-256; cada release publica también `WRBoost-vX.Y.Z.apk.sha256`.
- `setTxt()` evita reescribir textos de UI sin cambios (menos parpadeo/eventos de accesibilidad).

### Changed
- El ícono de launcher volvió a ser el rayo genérico de WR Boost (se quitó el símbolo de Wild Rift del ícono para evitar confusión de marca; los logos dentro de la app se mantienen con el aviso de no afiliación).

## [0.2.2] - 2026-12-24

### Fixed
- `Sh.exec()` ahora usa timeout, drena stderr y devuelve el código de salida; `Cat.aplicar`, `Cat.restaurar`, `Debloat` y `Fondo.cerrar` verifican los comandos antes de informar éxito. Solo se borran respaldos y preferencias tras una restauración verificada, y una lectura fallida ya no se guarda como `"null"`.
- La restauración del debloat usa `Debloat.habilitar()` (verificada) y conserva las claves de paquetes que no se pudieron rehabilitar.
- `showCapsDialog` ya no muestra diálogos con la Activity destruida.
- El trabajo en segundo plano reinicia sus banderas en todos los casos; el estado, el muestreo en vivo y las acciones del usuario usan ejecutores separados, y el estado solo se evalúa en la pestaña Estado.
- `MonitorService` usa un id de sesión por grabación y un hilo de control: detener e iniciar rápido ya no deja dos hilos grabando. No muestrea con la pantalla apagada, omite `atrace`/PSS con el juego cerrado, reduce los `dumpsys` duplicados y maneja el timeout del servicio `dataSync`.
- `Analisis` ahora ofrece el botón para aplicar la recomendación de subir escalado.
- Las copias `bk:*` se limpian tras una restauración verificada.
- El actualizador busca el asset exacto `WRBoost-v<versión>.apk`, exige HTTPS en cada redirección, limita el tamaño de descarga, valida el paquete del APK y abandona la sesión de `PackageInstaller` si falla.
- `Cat.capacidades` ya no promete modo custom cuando no pudo verificarlo; el panel sin datos no habilita presets de 90/120 Hz.
- `BootReceiver` usa `goAsync()` y se quitó `LOCKED_BOOT_COMPLETED` sin `directBootAware`.
- Se cerraron streams de CSV y se limpian filas de MediaStore si falla la escritura.
- Se eliminaron métodos sin uso (`Cat.uiHzActual`, `Monitor.guardarCsv`).
- `DISENO.md` quedó marcado como documento histórico.

### Changed
- Lecturas de respaldo y detección de capacidades agrupadas en menos llamadas de shell.
- Se agregaron pruebas unitarias JUnit (`app/src/test`) para versiones, debloat crítico, plan de restauración y análisis/CSV.

## [0.2.1] - 2026-12-24

### Changed
- Debloat: si las apps prescindibles de la lista ya están deshabilitadas, al pulsar "Elegir apps a deshabilitar" (wizard) o "Debloat (apps prescindibles)" (Equipo) se muestra un modal indicando que ya se deshabilitaron las apps principales del debloat. Se quitó la opción de reactivar apps desde ese diálogo; para volver a habilitarlas se usa **Restaurar todo** en Estado.

## [0.2.0] - 2026-12-24

### Added
- **Wizard inicial** (solo la primera vez que se abre la app): introducción → debloat opcional → revisión de capacidades del equipo → listo, y al terminar entra a las pestañas de siempre (arranca en Juegos si se elige "Empezar a optimizar"). Se guarda `wizard_done` en preferencias y se puede repetir desde **Equipo → Repetir guía**.
- **Aviso de Shizuku al comenzar la guía**: si Shizuku no está conectado, un modal advierte que sin él no se pueden aplicar optimizaciones, debloat ni monitor. Si no está instalado, ofrece un enlace a Play Store; si está instalado pero inactivo (o sin permiso), ofrece un enlace a la guía oficial para activar la depuración inalámbrica (`https://shizuku.rikka.app/guide/setup/#start-via-wireless-debugging`). Se puede continuar de todos modos.
- **Aviso al saltar la guía**: "Saltar guía" muestra un modal explicando que la guía es esencial para el funcionamiento correcto de la app, con opción de completarla (deja en el mismo paso, para que "Comenzar" haga la validación de Shizuku) o saltarla de todos modos.
- **Reiniciar todo y repetir la guía**: botón en la pantalla principal que restaura los ajustes originales (`Cat.restaurar`), reactiva las apps deshabilitadas por el debloat, borra las preferencias y archivos internos del monitor, y vuelve al paso 1 del wizard. Si hay respaldos y Shizuku no está conectado, no permite reiniciar para no perder los backups.
- **Debloat reversible**: lista curada y conservadora de apps prescindibles por OEM (Oplus, Xiaomi) y genéricas (Google), mostrando solo las instaladas; se deshabilitan con `pm disable-user --user 0` vía Shizuku, se guarda backup (`bk:pkg:*`) y se reactivan desde el mismo paso o con **Restaurar todo** (`pm enable --user 0`). Lista negra de paquetes críticos. Accesible también desde **Equipo → Debloat (apps prescindibles)**.
- El aviso automático "Qué se puede hacer en este equipo" ahora forma parte del paso de capacidades del wizard (sigue disponible en Equipo).
- Emulador local de desarrollo (`tools/emu.ps1` + AVD `wr_phone` y `wr_tablet`) para probar la UI sin el teléfono.
- **Logos vectorizados** (VectorDrawable, sin fondos ni cuadros): `wr_logo.xml` (logo de Wild Rift en naranja/cyan) y `wr_glyph.xml` (símbolo cyan). Se muestran en el paso 1 y en los títulos del wizard, en el encabezado principal, en la pestaña Juegos (logo + ícono en la fila del juego) y el símbolo se usa como ícono de launcher.
- **Actualizaciones desde GitHub Releases**: al abrir la app consulta `releases/latest` y, si hay una versión más nueva que la instalada, muestra un aviso con las notas del release (una vez por versión, `last_update_notified`). Botón **Buscar actualización** en la pantalla principal y versión instalada en Equipo. Descarga el APK del asset del release con `HttpURLConnection` y lo instala con `PackageInstaller` (permisos nuevos `INTERNET` y `REQUEST_INSTALL_PACKAGES`, flujo de autorización de apps desconocidas). Requiere que el APK nuevo esté firmado con la misma clave que el instalado.

### Changed
- Todos los textos en español de la app pasaron a **español neutro** (sin voseo: "Querés" → "Quieres", "usás" → "usas", "tocá" → "toca", etc.), incluido el README.
- **Firma estable de release**: `app/build.gradle` firma `buildTypes.release` con una keystore propia leída de `keystore.properties` (ignorado por git junto con `*.jks` y `*.keystore`). `WRBoost.apk` pasó a ser el APK de release firmado. Las versiones nuevas firmadas con esta clave se pueden actualizar entre sí; la primera de ellas (p. ej. v0.2.0) requiere desinstalar una vez la v0.1.2 anterior, firmada con la debug keystore.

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
