# Emulador Android para probar WR Boost sin el telefono (AVDs: wr_phone 720x1600, wr_tablet 1280x800).
# Uso: .\tools\emu.ps1 -Action start -Avd wr_phone            (ventana visible)
#      .\tools\emu.ps1 -Action start -Avd wr_phone -Headless  (sin ventana, para dumps/capturas)
#      .\tools\emu.ps1 -Action install   (instala game_optimizer\WRBoost.apk con -r, conserva datos)
#      .\tools\emu.ps1 -Action fresh     (borra datos de la app y la abre: wizard de cero)
#      .\tools\emu.ps1 -Action shot -Out ruta.png | -Action dump | -Action stop
param(
    [Parameter(Mandatory = $true)]
    [ValidateSet("start", "stop", "install", "fresh", "launch", "shot", "dump")]
    [string]$Action,
    [string]$Avd = "wr_phone",
    [string]$Apk = "",
    [string]$Out = "",
    [switch]$Headless
)

$ErrorActionPreference = "Continue"
$tool = "$env:TEMP\opencode\android-build"
$env:ANDROID_HOME = "$tool\sdk"
$env:ANDROID_SDK_ROOT = "$tool\sdk"
$adb = "$tool\sdk\platform-tools\adb.exe"
$emu = "$tool\sdk\emulator\emulator.exe"
$pkg = "com.martin.wrboost"
if ($Avd -eq "wr_tablet") { $port = 5556 } else { $port = 5554 }
$serial = "emulator-$port"
if ($Apk -eq "") { $Apk = Join-Path $PSScriptRoot "..\WRBoost.apk" }

function Wait-Boot {
    for ($i = 0; $i -lt 180; $i++) {
        $b = (& $adb -s $serial shell getprop sys.boot_completed 2>$null | Out-String).Trim()
        if ($b -eq "1") {
            # que termine el boot inicial
            Start-Sleep -Seconds 3
            return
        }
        Start-Sleep -Seconds 2
    }
    throw "El emulador $serial no termino de bootear"
}

switch ($Action) {
    "start" {
        $running = (& $adb devices | Select-String -Pattern "^$serial\s+device")
        if (-not $running) {
            $emuArgs = "-avd $Avd -port $port -no-audio -no-boot-anim -no-snapshot"
            if ($Headless) {
                $emuArgs += " -no-window -gpu swiftshader_indirect"
                Start-Process $emu -ArgumentList $emuArgs -WindowStyle Hidden
            } else {
                Start-Process $emu -ArgumentList $emuArgs
            }
        }
        Wait-Boot
        "listo: $serial ($Avd)"
    }
    "stop" {
        & $adb -s $serial emu kill 2>$null | Out-Null
        "detenido: $serial"
    }
    "install" {
        & $adb -s $serial install -r $Apk
    }
    "fresh" {
        & $adb -s $serial shell pm clear $pkg | Out-Null
        & $adb -s $serial shell am start -n "$pkg/.MainActivity" | Out-Null
        "app limpia y abierta"
    }
    "launch" {
        & $adb -s $serial shell am start -n "$pkg/.MainActivity" | Out-Null
    }
    "shot" {
        if ($Out -eq "") { $Out = "$env:TEMP\opencode\emu_$Avd.png" }
        & $adb -s $serial shell screencap -p /sdcard/wr_shot.png | Out-Null
        & $adb -s $serial pull /sdcard/wr_shot.png $Out | Out-Null
        $Out
    }
    "dump" {
        & $adb -s $serial shell "uiautomator dump /sdcard/w.xml >/dev/null; cat /sdcard/w.xml"
    }
}
