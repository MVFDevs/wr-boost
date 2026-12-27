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
    public void readCommandQuotesValuesToAvoidGlobbing() {
        String cmd = Cat.cmdLectura("com.riotgames.league.wildrift");
        assertTrue(cmd.contains("echo modes=\"$(cmd game list-modes com.riotgames.league.wildrift"));
        assertFalse(cmd.contains("=$("));
    }

    @Test
    public void readCommandOnlyQueriesOplusSettingsOnOplus() {
        DeviceProfile xiaomi = new DeviceProfile();
        xiaomi.oem = "XIAOMI";
        xiaomi.sdk = 36;
        String cmdX = Cat.cmdLectura("com.riotgames.league.wildrift", xiaomi);
        assertFalse(cmdX.contains("assistant_space_enable"));
        assertFalse(cmdX.contains("oplus.game.assistant"));
        assertFalse(cmdX.contains("high_performance_mode_on"));

        DeviceProfile oplus = new DeviceProfile();
        oplus.oem = "OPLUS";
        oplus.sdk = 36;
        String cmdO = Cat.cmdLectura("com.riotgames.league.wildrift", oplus);
        assertTrue(cmdO.contains("assistant_space_enable"));
        assertTrue(cmdO.contains("oplus.game.assistant.esports_network_enhancement_switch"));
        assertTrue(cmdO.contains("high_performance_mode_on"));
    }

    @Test
    public void readCommandSkipsUnsupportedCapabilities() {
        DeviceProfile moto = new DeviceProfile();
        moto.oem = "AOSP";
        moto.sdk = 30;
        moto.matchContent = false;
        moto.cmdGame = false;
        String cmd = Cat.cmdLectura("com.riotgames.league.wildrift", moto);
        assertFalse(cmd.contains("get-match-content-frame-rate-pref"));
        assertFalse(cmd.contains("cmd game list-modes"));
        assertFalse(cmd.contains("cmd game list-configs"));
        assertTrue(cmd.contains("min_refresh_rate"));
        assertTrue(cmd.contains("zen_mode"));

        DeviceProfile old = new DeviceProfile();
        old.oem = "AOSP";
        old.sdk = 29;
        assertFalse(Cat.cmdLectura("", old).contains("min_refresh_rate"));
    }

    @Test
    public void refreshOpsBouncesThroughZeroBeforeTarget() {
        String ops = Cat.refreshOps(90);
        int min0 = ops.indexOf("settings put system min_refresh_rate 0.0 || fail=1;");
        int peak0 = ops.indexOf("settings put system peak_refresh_rate 0.0 || fail=1;");
        int min90 = ops.indexOf("settings put system min_refresh_rate 90.0 || fail=1;");
        int peak90 = ops.indexOf("settings put system peak_refresh_rate 90.0 || fail=1;");
        assertTrue(min0 >= 0 && peak0 > min0 && min90 > peak0 && peak90 > min90);
    }

    @Test
    public void perfilEnforceCmdOnlyWhenGameForegroundAndNotCustom() {
        String cmd = PerfilService.enforceCmd("com.riotgames.league.wildrift", 90, 0.65f);
        assertTrue(cmd.contains("pidof com.riotgames.league.wildrift"));
        assertTrue(cmd.contains("topResumedActivity"));
        assertTrue(cmd.contains("cmd game list-modes com.riotgames.league.wildrift"));
        assertTrue(cmd.contains("grep -q 'current mode: custom' && exit 0"));
        assertTrue(cmd.contains("cmd game set --fps 90 --downscale 0.65 com.riotgames.league.wildrift"));
        assertTrue(cmd.contains("cmd game mode custom com.riotgames.league.wildrift"));
        assertEquals(null, PerfilService.enforceCmd("pkg; rm -rf /", 90, 0.65f));
        assertEquals(null, PerfilService.enforceCmd("", 90, 0.65f));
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

    @Test
    public void perfilServiceOnlyOnOplusWithCmdGame() {
        DeviceProfile dp = new DeviceProfile();
        assertFalse(PerfilService.soportado(dp));
        assertFalse(PerfilService.soportado(null));
        dp.oem = "XIAOMI";
        dp.cmdGame = true;
        assertFalse(PerfilService.soportado(dp));
        dp.oem = "OPLUS";
        dp.cmdGame = false;
        assertFalse(PerfilService.soportado(dp));
        dp.cmdGame = true;
        assertTrue(PerfilService.soportado(dp));
    }
}
