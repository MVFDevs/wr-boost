package com.martin.wrboost;

import org.junit.Test;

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
}
