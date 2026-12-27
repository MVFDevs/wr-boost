package com.martin.wrboost;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;

public class BootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        final Context c = context.getApplicationContext();
        final PendingResult pending = goAsync();
        new Thread(() -> {
            try {
                SharedPreferences prefs = c.getSharedPreferences(Cat.PREFS, Context.MODE_PRIVATE);
                boolean applied = prefs.getBoolean("applied", false);
                if (!applied) return;
                if (!Sh.ready()) {
                    Diag.log(c, "boot", "perfil aplicado pero Shizuku no listo; no se reaplica");
                    return;
                }
                String pkg = prefs.getString("lastGame", "");
                int preset = prefs.getInt("lastPreset", 60);
                float escala = prefs.getFloat("scale:" + pkg, Cat.escala(preset));
                DeviceProfile dp = DeviceProfile.load(c);
                if (dp != null && Cat.aplicar(c, dp, pkg, preset, escala) && PerfilService.soportado(dp)) {
                    // En Android 15+ el arranque de FGS desde BOOT_COMPLETED puede estar limitado; start() lo ignora.
                    PerfilService.start(c);
                }
            } catch (Throwable ignored) {
            } finally {
                try {
                    pending.finish();
                } catch (Throwable ignored) {}
            }
        }, "wrboost-boot").start();
    }
}
