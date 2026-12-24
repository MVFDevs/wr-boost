package com.martin.wrboost;

import org.junit.Test;

import java.util.Arrays;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class AnalisisTest {
    private static String row(String... cols) {
        return String.join(",", cols);
    }

    @Test
    public void parseCsvReadsOld21AndNew26Columns() {
        String oldRow = row("2026-12-19 01:00:00", "59.5", "55", "60", "0", "16.7", "20", "5.0",
                "45", "90", "400", "600", "1", "70", "65", "47", "38.0", "3000", "1200", "60", "1");
        String newRow = row("2026-12-19 01:00:09", "59.8", "58", "60", "0", "16.7", "19", "2.0",
                "50", "95", "420", "650", "0", "72", "66", "45", "37.5", "2900", "1400", "60", "1",
                "1200", "300", "350", "900", "6.5");
        String csv = "time,header\n" + oldRow + "\n" + newRow + "\nbasura\n";
        java.util.List<Monitor.Muestra> ms = Analisis.parseCsv(csv);
        assertEquals(2, ms.size());
        assertFalse(ms.get(0).fpsAvg == 0);
        assertEquals(0, ms.get(0).gameSwapMb);
        assertEquals(0, ms.get(0).zramPhysMb);
        assertEquals(350, ms.get(1).gameSwapMb);
        assertEquals(6.5, ms.get(1).kswapdPct, 0.001);
        assertEquals(1200, ms.get(1).swapUsedMb);
    }

    @Test
    public void raiseScaleRecommendationHasAction() {
        DeviceProfile dp = new DeviceProfile();
        dp.panelHz.add(60);
        dp.downscaleOpciones = new float[]{0.5f, 0.55f, 0.6f, 0.65f, 0.7f, 0.75f, 0.8f};
        Monitor.Muestra m = new Monitor.Muestra();
        m.running = 1;
        m.fpsAvg = 60;
        m.fpsMin = 59;
        m.jank = 1;
        m.gpuLoadAvg = 40;
        m.gpuLoadMax = 50;
        m.thermal = 0;
        m.tempSkin = 40;
        m.ramFree = 1500;
        Analisis.Resultado r = Analisis.analizar(null, Arrays.asList(m, m, m), dp, 60, 0.7f);
        assertEquals("scale", r.accionTipo);
        assertEquals(0.75f, r.accionEscala, 0.001f);
        assertFalse(r.recomendaciones.isEmpty());
    }

    @Test
    public void swapPressureSuggestsClosingApps() {
        DeviceProfile dp = new DeviceProfile();
        Monitor.Muestra m = new Monitor.Muestra();
        m.running = 1;
        m.fpsAvg = 60;
        m.fpsMin = 59;
        m.gpuLoadAvg = 50;
        m.thermal = 0;
        m.tempSkin = 40;
        m.gameSwapMb = 400;
        m.kswapdPct = 6;
        m.memAvailMb = 500;
        Analisis.Resultado r = Analisis.analizar(null, Arrays.asList(m, m, m), dp, 60, 0.7f);
        assertTrue(r.sugerirCerrarApps);
        assertTrue(r.recomendaciones.size() >= 1);
    }
}
