package com.martin.wrboost;

import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

// Pestana Equipo: datos del dispositivo, herramientas y mantenimiento agrupados en tarjetas.
final class EquipoPage {
    interface Listener {
        void onShowCaps();
        void onDebloat();
        void onReplayGuide();
        void onCheckUpdate();
        void onFullReset();
    }

    private final Ui ui;
    private final SharedPreferences prefs;
    private final Listener listener;
    final LinearLayout root;
    private final LinearLayout deviceBox;
    private View btnCheckUpdate, btnFullReset;

    EquipoPage(Ui ui, SharedPreferences prefs, Listener l) {
        this.ui = ui;
        this.prefs = prefs;
        this.listener = l;
        root = ui.page();
        root.addView(ui.section(ui.str(R.string.section_device)));
        deviceBox = ui.page();
        root.addView(deviceBox);
        rebuild(null, 0, ui.versionInstalada());
    }

    void setCheckUpdateEnabled(boolean enabled) {
        if (btnCheckUpdate != null) btnCheckUpdate.setEnabled(enabled);
    }

    void setFullResetEnabled(boolean enabled) {
        if (btnFullReset != null) btnFullReset.setEnabled(enabled);
    }

    void rebuild(DeviceProfile dp, int gameCount, String version) {
        deviceBox.removeAllViews();
        if (dp != null) {
            LinearLayout info = ui.groupCard();
            addInfoRow(info, ui.str(R.string.dev_version), version);
            addInfoRow(info, ui.str(R.string.dev_model), dp.model);
            addInfoRow(info, ui.str(R.string.dev_oem), ui.skinLabel(dp) + " \u00b7 " + dp.manufacturer);
            addInfoRow(info, ui.str(R.string.dev_soc), dp.soc);
            addInfoRow(info, ui.str(R.string.dev_ram), ui.str(R.string.ram_format, dp.ramMb));
            addInfoRow(info, ui.str(R.string.dev_android), ui.str(R.string.android_format, dp.androidRel, dp.sdk));
            addInfoRow(info, ui.str(R.string.dev_panel), ui.str(R.string.panel_format, dp.panelMaxHz));
            StringBuilder modes = new StringBuilder();
            for (int hz : dp.panelHz) {
                if (modes.length() > 0) modes.append(", ");
                modes.append(hz);
            }
            addInfoRow(info, ui.str(R.string.dev_modes), modes.length() > 0 ? modes + " Hz" : ui.str(R.string.val_na));
            addInfoRow(info, ui.str(R.string.dev_active), ui.str(R.string.active_format, dp.activeHz));
            String capUnknown = ui.str(R.string.cap_unknown);
            String yes = ui.str(R.string.cap_yes), no = ui.str(R.string.cap_no);
            addInfoRow(info, ui.str(R.string.dev_cap_game), !dp.shizuku ? capUnknown : (dp.cmdGame ? yes : no));
            addInfoRow(info, ui.str(R.string.dev_cap_interv), !dp.shizuku ? capUnknown : (dp.cmdGameInterventions ? yes : no));
            addInfoRow(info, ui.str(R.string.dev_cap_match), !dp.shizuku ? capUnknown : (dp.matchContent ? yes : no));
            addInfoRow(info, ui.str(R.string.dev_cap_dnd), !dp.shizuku ? capUnknown : (dp.dnd ? yes : no));
            addInfoRow(info, ui.str(R.string.dev_cap_atrace), !dp.shizuku ? capUnknown : (dp.atraceGfx ? yes : no));
            addInfoRow(info, ui.str(R.string.dev_cap_thermal), !dp.shizuku ? capUnknown : (dp.thermal ? yes : no));
            addInfoRow(info, ui.str(R.string.dev_games), String.valueOf(gameCount));
            deviceBox.addView(info, ui.lpBtn(ui.dp(12)));
        } else {
            LinearLayout empty = ui.groupCard();
            empty.setPadding(ui.dp(16), ui.dp(16), ui.dp(16), ui.dp(16));
            TextView msg = ui.text(ui.str(R.string.equipo_need_shizuku), Ui.C_MUTED, 13, false);
            msg.setLineSpacing(0, 1.2f);
            empty.addView(msg);
            deviceBox.addView(empty, ui.lpBtn(ui.dp(12)));
        }

        deviceBox.addView(ui.section(ui.str(R.string.section_tools)));
        LinearLayout tools = ui.groupCard();
        if (dp != null) {
            ui.addActionRow(tools, ui.str(R.string.btn_caps), ui.str(R.string.tool_caps_sub), Ui.C_TEXT,
                    listener::onShowCaps);
            ui.addActionRow(tools, ui.str(R.string.debloat_btn), ui.str(R.string.tool_debloat_sub), Ui.C_TEXT,
                    listener::onDebloat);
        }
        ui.addActionRow(tools, ui.str(R.string.wiz_reopen), ui.str(R.string.tool_guide_sub), Ui.C_TEXT,
                listener::onReplayGuide);
        deviceBox.addView(tools, ui.lpBtn(ui.dp(12)));

        deviceBox.addView(ui.section(ui.str(R.string.section_maintenance)));
        LinearLayout maint = ui.groupCard();
        btnCheckUpdate = ui.addActionRow(maint, ui.str(R.string.btn_check_update), ui.str(R.string.tool_update_sub),
                Ui.C_TEXT, listener::onCheckUpdate);
        final TextView autoVal = ui.text("", Ui.C_ACCENT, 13, true);
        final Runnable toggleAuto = () -> {
            boolean now = !prefs.getBoolean("auto_update_check", true);
            prefs.edit().putBoolean("auto_update_check", now).apply();
            ui.setTxt(autoVal, ui.str(now ? R.string.toggle_on : R.string.toggle_off));
            autoVal.setTextColor(now ? Ui.C_ACCENT : Ui.C_MUTED);
        };
        ui.addValueRow(maint, ui.str(R.string.dev_auto_update), ui.str(R.string.dev_auto_update_sub), Ui.C_TEXT,
                autoVal, toggleAuto);
        boolean autoOn = prefs.getBoolean("auto_update_check", true);
        ui.setTxt(autoVal, ui.str(autoOn ? R.string.toggle_on : R.string.toggle_off));
        autoVal.setTextColor(autoOn ? Ui.C_ACCENT : Ui.C_MUTED);
        ui.addActionRow(maint, ui.str(R.string.dev_diag), ui.str(R.string.tool_diag_sub), Ui.C_TEXT,
                this::showDiagDialog);
        ui.addActionRow(maint, ui.str(R.string.dev_about), ui.str(R.string.tool_about_sub), Ui.C_TEXT,
                this::showAboutDialog);
        deviceBox.addView(maint, ui.lpBtn(ui.dp(12)));

        LinearLayout danger = ui.groupCard();
        btnFullReset = ui.addActionRow(danger, ui.str(R.string.btn_full_reset), ui.str(R.string.tool_reset_sub),
                Ui.C_RED, listener::onFullReset);
        deviceBox.addView(danger, ui.lpBtn(0));
    }

    private void addInfoRow(LinearLayout parent, String label, String value) {
        ui.addDivider(parent);
        LinearLayout row = ui.row();
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(ui.dp(16), ui.dp(12), ui.dp(16), ui.dp(12));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        row.addView(ui.text(label, Ui.C_MUTED, 13, false), new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        TextView v = ui.text(value, Ui.C_TEXT, 13, true);
        v.setGravity(Gravity.END);
        v.setFontFeatureSettings("tnum");
        LinearLayout.LayoutParams vlp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        vlp.setMargins(ui.dp(12), 0, 0, 0);
        row.addView(v, vlp);
        parent.addView(row, lp);
    }

    private void showDiagDialog() {
        final String log = Diag.leer(ui.a);
        TextView tv = ui.text(log.isEmpty() ? ui.str(R.string.diag_empty) : log, Ui.C_TEXT, 12, false);
        tv.setTypeface(Typeface.MONOSPACE);
        tv.setTextIsSelectable(true);
        tv.setLineSpacing(0, 1.1f);
        tv.setPadding(ui.dp(20), ui.dp(8), ui.dp(20), ui.dp(4));
        ScrollView sv = new ScrollView(ui.a);
        sv.addView(tv);
        new AlertDialog.Builder(ui.a)
                .setTitle(R.string.diag_title)
                .setView(sv)
                .setPositiveButton(R.string.diag_copy, (d, w) -> {
                    try {
                        ClipboardManager cm = (ClipboardManager) ui.a.getSystemService(Context.CLIPBOARD_SERVICE);
                        if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("WR Boost log", log));
                        ui.toast(R.string.diag_copied);
                    } catch (Throwable t) {
                        ui.toast(R.string.toast_action_fail);
                    }
                })
                .setNeutralButton(R.string.diag_clear, (d, w) -> {
                    Diag.limpiar(ui.a);
                    ui.toast(R.string.diag_cleared);
                })
                .setNegativeButton(R.string.diag_close, null)
                .show();
    }

    private void showAboutDialog() {
        LinearLayout box = ui.page();
        box.setPadding(ui.dp(24), ui.dp(8), ui.dp(24), ui.dp(4));
        TextView body = ui.text(ui.str(R.string.about_body, ui.versionInstalada()), Ui.C_TEXT, 14, false);
        body.setLineSpacing(0, 1.15f);
        box.addView(body);
        addAboutLink(box, ui.str(R.string.about_link_repo), ui.dp(16), () -> ui.openUrl("https://github.com/MVFDevs/wr-boost"));
        addAboutLink(box, ui.str(R.string.about_link_shizuku), ui.dp(8), () -> ui.openUrl("https://shizuku.rikka.app/"));
        addAboutLink(box, ui.str(R.string.about_link_licenses), ui.dp(8), this::showLicensesDialog);
        new AlertDialog.Builder(ui.a)
                .setTitle(R.string.about_title)
                .setView(box)
                .setPositiveButton(R.string.cap_ok, null)
                .show();
    }

    private void addAboutLink(LinearLayout box, String label, int topPad, Runnable onClick) {
        TextView link = ui.text(label, Ui.C_ACCENT, 14, true);
        link.setPaintFlags(link.getPaintFlags() | Paint.UNDERLINE_TEXT_FLAG);
        link.setPadding(0, topPad, 0, ui.dp(4));
        link.setOnClickListener(v -> onClick.run());
        box.addView(link);
    }

    private void showLicensesDialog() {
        StringBuilder sb = new StringBuilder(ui.str(R.string.about_licenses_body));
        String license = "";
        try (BufferedReader br = new BufferedReader(new InputStreamReader(ui.a.getAssets().open("shizuku_LICENSE.txt"), StandardCharsets.UTF_8))) {
            StringBuilder tmp = new StringBuilder();
            String line;
            while ((line = br.readLine()) != null) tmp.append(line).append('\n');
            license = tmp.toString().trim();
        } catch (Throwable ignored) {}
        if (!license.isEmpty()) sb.append("\n\n").append(license);
        TextView tv = ui.text(sb.toString(), Ui.C_TEXT, 12, false);
        tv.setLineSpacing(0, 1.1f);
        tv.setPadding(ui.dp(20), ui.dp(8), ui.dp(20), ui.dp(4));
        ScrollView sv = new ScrollView(ui.a);
        sv.addView(tv);
        new AlertDialog.Builder(ui.a)
                .setTitle(R.string.about_licenses_title)
                .setView(sv)
                .setPositiveButton(R.string.cap_ok, null)
                .show();
    }
}
