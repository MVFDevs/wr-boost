package com.martin.wrboost;

import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;

import java.util.ArrayList;
import java.util.List;

final class Juegos {
    static final String WILD_RIFT = "com.riotgames.league.wildrift";

    static final class Juego {
        final String label, pkg;

        Juego(String label, String pkg) {
            this.label = label;
            this.pkg = pkg;
        }
    }

    private Juegos() {}

    // Solo Wild Rift: la optimizacion no se ha probado con otros juegos.
    static List<Juego> listar(Context c) {
        List<Juego> out = new ArrayList<>();
        PackageManager pm = c.getPackageManager();
        boolean instalado = false;
        try {
            pm.getPackageInfo(WILD_RIFT, 0);
            instalado = true;
        } catch (Throwable ignored) {}
        if (!instalado) {
            Intent i = new Intent(Intent.ACTION_MAIN);
            i.addCategory(Intent.CATEGORY_LAUNCHER);
            List<ResolveInfo> ris = pm.queryIntentActivities(i, 0);
            if (ris != null) {
                for (ResolveInfo ri : ris) {
                    ApplicationInfo ai = ri.activityInfo != null ? ri.activityInfo.applicationInfo : null;
                    if (ai != null && WILD_RIFT.equals(ai.packageName)) {
                        instalado = true;
                        break;
                    }
                }
            }
        }
        if (!instalado) return out;

        String label = "Wild Rift";
        try {
            ApplicationInfo ai = pm.getApplicationInfo(WILD_RIFT, 0);
            label = String.valueOf(ai.loadLabel(pm));
        } catch (Throwable ignored) {}
        out.add(new Juego(label, WILD_RIFT));
        return out;
    }
}
