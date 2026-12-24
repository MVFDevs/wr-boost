package com.martin.wrboost;

import org.junit.Test;

import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class CatTest {
    @Test
    public void formatHelpers() {
        assertEquals("0.7", Cat.fmtDownscale(0.70f));
        assertEquals("0.65", Cat.fmtDownscale(0.65f));
        assertEquals("0.6", Cat.fmtDownscale(0.60f));
        assertEquals(0.70f, Cat.escala(60), 0.001f);
        assertEquals(0.65f, Cat.escala(90), 0.001f);
        assertEquals(0.60f, Cat.escala(120), 0.001f);
    }

    @Test
    public void restorePlanBuildsCheckedCommandsAndValidatesInput() {
        Map<String, Object> all = new LinkedHashMap<>();
        all.put("bk:global:window_animation_scale", "1.0");
        all.put("bk:global:assistant_space_enable", "null");
        all.put("bk:display:match", "0");
        all.put("bk:game:mode:com.riotgames.league.wildrift", "standard");
        all.put("bk:game:fps:com.riotgames.league.wildrift", "30");
        all.put("bk:game:scale:com.riotgames.league.wildrift", "0.9");
        all.put("bk:pkg:com.heytap.browser", "1");
        all.put("bk:pkg:com.android.systemui", "1");
        all.put("bk:global:key;rm", "x");
        all.put("bk:global:test", "a'b");

        Cat.RestaurarPlan plan = Cat.planRestaurar(all);
        assertTrue(plan.cmd.startsWith("fail=0; "));
        assertTrue(plan.cmd.endsWith("exit $fail"));
        assertTrue(plan.cmd.contains("settings put global window_animation_scale '1.0' || fail=1;"));
        assertTrue(plan.cmd.contains("settings delete global assistant_space_enable || fail=1;"));
        assertTrue(plan.cmd.contains("cmd display set-match-content-frame-rate-pref 0 || fail=1;"));
        assertTrue(plan.cmd.contains("cmd game set --fps 30 --downscale 0.9 com.riotgames.league.wildrift || fail=1;"));
        assertTrue(plan.cmd.contains("cmd game mode standard com.riotgames.league.wildrift || fail=1;"));
        assertTrue(plan.cmd.contains("settings put global test 'a'\\''b' || fail=1;"));
        assertFalse(plan.cmd.contains("key;rm"));
        assertEquals(1, plan.pkgPkgs.size());
        assertTrue(plan.pkgPkgs.contains("com.heytap.browser"));
    }

    @Test
    public void emptyPanelDoesNotSupportHighRefreshRates() {
        DeviceProfile dp = new DeviceProfile();
        assertFalse(dp.soportaHz(90));
        assertFalse(dp.soportaHz(120));
        dp.panelHz.add(120);
        assertTrue(dp.soportaHz(120));
        assertFalse(dp.soportaHz(90));
    }
}
