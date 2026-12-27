package com.martin.wrboost;

import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

// Pestana Analisis: estado vacio, resumen de la ultima grabacion y recomendaciones aplicables.
final class AnalisisPage {
    interface Listener {
        void onGoMonitor();
        void onApplyRecommendation(String tipo, int preset, float escala);
        void onCloseApps();
    }

    private final Ui ui;
    private final Listener listener;
    final LinearLayout root;
    private final LinearLayout anEmptyBox, anDataBox, anRowsBox, anRecsBox;
    private final TextView anInfo;
    private final Button btnAnAction, btnAnClose;
    private final Map<String, View[]> anRows = new LinkedHashMap<>();
    private String accionTipo;
    private int accionPreset;
    private float accionEscala;

    AnalisisPage(Ui ui, Listener l) {
        this.ui = ui;
        this.listener = l;
        root = ui.page();
        root.addView(ui.section(ui.str(R.string.section_analysis)));

        anEmptyBox = ui.groupCard();
        anEmptyBox.setPadding(ui.dp(16), ui.dp(16), ui.dp(16), ui.dp(14));
        TextView anEmptyMsg = ui.text(ui.str(R.string.an_none), Ui.C_MUTED, 13, false);
        anEmptyMsg.setLineSpacing(0, 1.2f);
        anEmptyBox.addView(anEmptyMsg);
        Button btnAnGoMonitor = ui.buttonTonal(ui.str(R.string.an_go_monitor));
        btnAnGoMonitor.setOnClickListener(v -> listener.onGoMonitor());
        LinearLayout.LayoutParams goLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        goLp.topMargin = ui.dp(12);
        anEmptyBox.addView(btnAnGoMonitor, goLp);
        root.addView(anEmptyBox);

        anDataBox = ui.page();
        anDataBox.setVisibility(View.GONE);
        root.addView(anDataBox);
        anInfo = ui.text(ui.str(R.string.an_none), Ui.C_MUTED, 13, false);
        anInfo.setLineSpacing(0, 1.15f);
        anInfo.setPadding(0, ui.dp(2), 0, ui.dp(10));
        anDataBox.addView(anInfo);
        anRowsBox = ui.page();
        anDataBox.addView(anRowsBox);
        anDataBox.addView(ui.section(ui.str(R.string.an_recs)));
        anRecsBox = ui.page();
        anDataBox.addView(anRecsBox);
        btnAnAction = ui.button(ui.str(R.string.an_btn_apply), true);
        btnAnAction.setVisibility(View.GONE);
        btnAnAction.setOnClickListener(v -> {
            if (accionTipo != null) listener.onApplyRecommendation(accionTipo, accionPreset, accionEscala);
        });
        LinearLayout.LayoutParams anBtnLp = ui.lpBtn(ui.dp(8));
        anBtnLp.topMargin = ui.dp(8);
        anDataBox.addView(btnAnAction, anBtnLp);
        btnAnClose = ui.buttonTonal(ui.str(R.string.btn_bg_apps));
        btnAnClose.setVisibility(View.GONE);
        btnAnClose.setOnClickListener(v -> listener.onCloseApps());
        anDataBox.addView(btnAnClose, ui.lpBtn(ui.dp(4)));
    }

    void setActionEnabled(boolean enabled) {
        btnAnAction.setEnabled(enabled);
    }

    void hideAction() {
        btnAnAction.setVisibility(View.GONE);
    }

    void reset() {
        anInfo.setText(R.string.an_none);
        anEmptyBox.setVisibility(View.VISIBLE);
        anDataBox.setVisibility(View.GONE);
        anRowsBox.removeAllViews();
        anRows.clear();
        anRecsBox.removeAllViews();
        accionTipo = null;
        btnAnAction.setVisibility(View.GONE);
        btnAnClose.setVisibility(View.GONE);
    }

    void render(Analisis.Resultado r, String name) {
        anRowsBox.removeAllViews();
        anRows.clear();
        anRecsBox.removeAllViews();
        accionTipo = null;
        btnAnAction.setVisibility(View.GONE);
        btnAnClose.setVisibility(View.GONE);
        if (!r.hayDatos) {
            anEmptyBox.setVisibility(View.VISIBLE);
            anDataBox.setVisibility(View.GONE);
            return;
        }
        anEmptyBox.setVisibility(View.GONE);
        anDataBox.setVisibility(View.VISIBLE);
        anInfo.setText(ui.str(R.string.an_info_file,
                name == null || name.isEmpty() ? ui.str(R.string.none_dash) : name,
                String.valueOf(r.presetsUsados), Cat.fmtEscala(r.escalaUsada)));

        addAnRow("an_samples", ui.str(R.string.an_samples), Ui.ST_INFO, r.total + " \u00b7 " + r.enJuego);
        boolean fpsOk = r.conFps > 0 && r.fpsAvg >= r.presetsUsados - 4 && r.fpsMin >= Math.max(25, r.presetsUsados * 0.85);
        if (r.conFps > 0) {
            addAnRow("an_fps", ui.str(R.string.an_fps), fpsOk ? Ui.ST_OK : Ui.ST_BAD,
                    String.format(Locale.US, "%.1f \u00b7 %.1f", r.fpsAvg, r.fpsMin));
            addAnRow("an_jank", ui.str(R.string.an_jank), r.jankAvg <= 8 ? Ui.ST_OK : Ui.ST_BAD,
                    String.format(Locale.US, "%.1f %%", r.jankAvg));
        }
        if (r.gpuAvg > 0 || r.gpuMax > 0) {
            boolean gpuOk = r.gpuAvg < 85 && r.gpuMax < 97;
            addAnRow("an_gpu", ui.str(R.string.an_gpu), gpuOk ? Ui.ST_OK : Ui.ST_BAD,
                    String.format(Locale.US, "%.1f %% \u00b7 %.1f %%", r.gpuAvg, r.gpuMax));
        }
        boolean calorOk = r.thermalMax <= 1 && r.pctCalor < 15;
        addAnRow("an_thermal", ui.str(R.string.an_thermal), calorOk ? Ui.ST_OK : Ui.ST_BAD,
                r.thermalMax + " \u00b7 " + String.format(Locale.US, "%.1f %%", r.pctCalor));
        addAnRow("an_temps", ui.str(R.string.an_temps), Ui.ST_INFO,
                String.format(Locale.US, "%.0f \u00b7 %.0f \u00b0C", r.cpuMax, r.skinMax));
        if (r.ramMin > 0) {
            addAnRow("an_ram", ui.str(R.string.an_ram), r.ramMin >= 600 ? Ui.ST_OK : Ui.ST_BAD,
                    Math.round(r.ramMin) + " MB");
        }
        if (r.swapUsedMax > 0 || r.gameSwapMax > 0) {
            boolean swapOk = r.gameSwapMax < 300 && r.kswapdMax < 5.0 && (r.memAvailMin <= 0 || r.memAvailMin >= 600);
            addAnRow("an_swap", ui.str(R.string.mon_swap), swapOk ? Ui.ST_OK : Ui.ST_BAD,
                    ui.fmtMb((int) Math.round(r.swapUsedMax)) + " \u00b7 " + ui.fmtMb((int) Math.round(r.gameSwapMax)));
            if (r.kswapdMax > 0) {
                int kst = r.kswapdMax <= 2.0 ? Ui.ST_OK : (r.kswapdMax >= 5.0 ? Ui.ST_BAD : Ui.ST_INFO);
                addAnRow("an_kswapd", ui.str(R.string.mon_kswapd), kst, String.format(Locale.US, "%.1f %%", r.kswapdMax));
            }
            if (r.memAvailMin > 0) {
                addAnRow("an_memavail", ui.str(R.string.mon_memavail), r.memAvailMin >= 600 ? Ui.ST_OK : Ui.ST_BAD,
                        ui.fmtMb((int) Math.round(r.memAvailMin)));
            }
        }
        if (r.hz > 0) addAnRow("an_hz", ui.str(R.string.an_hz), Ui.ST_INFO, r.hz + " Hz");

        for (String rec : r.recomendaciones) {
            TextView card = ui.text(rec, Ui.C_TEXT_2, 14, false);
            card.setLineSpacing(0, 1.2f);
            card.setBackground(ui.shapeBg(Ui.C_CARD, Ui.C_OUTLINE, 12));
            card.setPadding(ui.dp(14), ui.dp(12), ui.dp(14), ui.dp(12));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.setMargins(0, 0, 0, ui.dp(8));
            anRecsBox.addView(card, lp);
        }
        if (r.accionTipo != null && r.accionTexto != null) {
            accionTipo = r.accionTipo;
            accionPreset = r.accionPreset;
            accionEscala = r.accionEscala;
            btnAnAction.setText(r.accionTexto);
            btnAnAction.setEnabled(true);
            btnAnAction.setVisibility(View.VISIBLE);
        }
        if (r.sugerirCerrarApps) {
            btnAnClose.setVisibility(View.VISIBLE);
        }
    }

    private void addAnRow(String key, String label, int state, String value) {
        View[] arr = ui.addCheckRow(anRowsBox, anRows, key, label, descFor(key));
        ui.setCheckRow(arr, state, value);
    }

    private String descFor(String key) {
        switch (key) {
            case "an_samples": return ui.str(R.string.desc_an_samples);
            case "an_fps": return ui.str(R.string.desc_an_fps);
            case "an_jank": return ui.str(R.string.desc_an_jank);
            case "an_gpu": return ui.str(R.string.desc_an_gpu);
            case "an_thermal": return ui.str(R.string.desc_an_thermal);
            case "an_temps": return ui.str(R.string.desc_an_temps);
            case "an_ram": return ui.str(R.string.desc_an_ram);
            case "an_hz": return ui.str(R.string.desc_an_hz);
            case "an_swap": return ui.str(R.string.desc_an_swap);
            case "an_kswapd": return ui.str(R.string.desc_an_kswapd);
            case "an_memavail": return ui.str(R.string.desc_an_memavail);
            default: return "";
        }
    }
}
