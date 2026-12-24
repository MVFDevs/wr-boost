package com.martin.wrboost;

import org.junit.Test;

import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.Set;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class DebloatTest {
    @Test
    public void criticalPackagesAreRejected() {
        assertTrue(Debloat.esCritico("com.android.systemui"));
        assertTrue(Debloat.esCritico("com.google.android.gms"));
        assertTrue(Debloat.esCritico("com.riotgames.league.wildrift"));
        assertTrue(Debloat.esCritico("moe.shizuku.privileged.api"));
        assertTrue(Debloat.esCritico("com.foo;rm -rf /"));
        assertTrue(Debloat.esCritico(null));
    }

    @Test
    public void curatedPackagesAreAllowed() {
        assertFalse(Debloat.esCritico("com.google.android.videos"));
        assertFalse(Debloat.esCritico("com.heytap.browser"));
        assertFalse(Debloat.esCritico("com.xiaomi.mipicks"));
    }

    @Test
    public void commandChecksEveryPackageAndExitsWithFailureFlag() {
        Set<String> pkgs = new LinkedHashSet<>(Arrays.asList("com.google.android.videos", "com.heytap.browser"));
        String disable = Debloat.cmdPaquetes(pkgs, false);
        assertTrue(disable.startsWith("fail=0; "));
        assertTrue(disable.contains("pm disable-user --user 0 com.google.android.videos || fail=1;"));
        assertTrue(disable.contains("pm disable-user --user 0 com.heytap.browser || fail=1;"));
        assertTrue(disable.endsWith("pm list packages -d; exit $fail"));
        String enable = Debloat.cmdPaquetes(pkgs, true);
        assertTrue(enable.contains("pm enable --user 0 com.google.android.videos || fail=1;"));
        assertFalse(enable.contains("disable-user"));
    }

    @Test
    public void parseDisabledPackagesIgnoresOtherLines() {
        String out = "Package com.foo new state: disabled-user\npackage:com.google.android.videos\n\npackage:com.heytap.browser\n";
        Set<String> dis = Debloat.parseDeshabilitados(out);
        assertEquals(2, dis.size());
        assertTrue(dis.contains("com.google.android.videos"));
        assertTrue(dis.contains("com.heytap.browser"));
        assertTrue(Debloat.parseDeshabilitados(null).isEmpty());
    }
}
