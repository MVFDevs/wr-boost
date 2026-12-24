package com.martin.wrboost;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class MonitorTest {
    @Test
    public void parseStatusReadsThermalMemoryAndSwap() {
        String st = "TH:Thermal Status: 2\n"
                + "TMP:mValue=71.2, mName=CPU\n"
                + "TMP:mValue=65.0, mName=GPU\n"
                + "TMP:mValue=45.0, mName=SKIN\n"
                + "PSS:TOTAL PSS: 3000,000K TOTAL SWAP PSS: 400,000K\n"
                + "FREE:Free RAM: 1,500,000K\n"
                + "ZR:ZRAM: 512,000K\n"
                + "HZ:mActiveRenderFrameRate=90.0\n"
                + "BT:temperature: 385\n"
                + "SWT:SwapTotal: 2000000 kB\n"
                + "SWF:SwapFree: 1500000 kB\n"
                + "MAV:MemAvailable: 1800000 kB\n"
                + "KS: 12.5% 100/kswapd0\n";
        Monitor.Muestra m = new Monitor.Muestra();
        Monitor.parseStatus(st, m);
        assertEquals(2, m.thermal);
        assertEquals(71, m.tempCpu);
        assertEquals(65, m.tempGpu);
        assertEquals(45, m.tempSkin);
        assertEquals(2929, m.pss);
        assertEquals(390, m.gameSwapMb);
        assertEquals(1464, m.ramFree);
        assertEquals(500, m.zramPhysMb);
        assertEquals(90, m.activeHz);
        assertEquals(385, m.battTemp10);
        assertEquals(488, m.swapUsedMb);
        assertEquals(1757, m.memAvailMb);
        assertEquals(12.5, m.kswapdPct, 0.001);
    }

    @Test
    public void parseTraceReadsFpsGpuAndFramePacing() {
        StringBuilder tr = new StringBuilder();
        for (int i = 0; i < 30; i++) {
            double t = 1000.0 + i * 0.016;
            tr.append("C|123|RenderRate|60\n");
            tr.append("C|123|gpu_3d_loading|").append(40 + (i % 2)).append("\n");
            tr.append("C|0|gpu_freq|500\n");
            String line = "  <idle>-0 [000] d..2 " + t + ": tracing_mark_write: C|123|QueuedBuffer|1\n";
            tr.append(line);
        }
        Monitor.Muestra m = new Monitor.Muestra();
        Monitor.parseTrace(tr.toString(), 123, m);
        assertEquals(60.0, m.fpsAvg, 0.001);
        assertEquals(60.0, m.fpsMin, 0.001);
        assertEquals(60.0, m.fpsMax, 0.001);
        assertTrue(m.gpuLoadAvg >= 40 && m.gpuLoadAvg <= 41);
        assertEquals(500, m.gpuFreqAvg);
        assertTrue(m.fpsQueue > 50 && m.fpsQueue < 70);
        assertTrue(m.frameMed > 10 && m.frameMed < 20);
    }
}
