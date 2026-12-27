package com.martin.wrboost;

import android.app.AlertDialog;
import android.graphics.Paint;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;
import java.util.function.BiConsumer;

// Wizard inicial de 4 pasos (intro, debloat, capacidades, listo); se puede repetir desde Equipo.
final class WizardPage {
    interface Listener {
        void onDebloat();
        void onCapabilities(DeviceProfile dp, String activeGame, BiConsumer<List<String>, List<String>> cb);
        void onInstallShizuku();
        void onFinish(int tabIdx);
    }

    private static final int STEPS = 4;
    private final Ui ui;
    private final Listener listener;
    final LinearLayout root;
    private TextView wizPerm;
    private int step = 0;
    private DeviceProfile dp;
    private String activeGame = "";

    WizardPage(Ui ui, Listener l) {
        this.ui = ui;
        this.listener = l;
        root = ui.page();
        root.setVisibility(View.GONE);
    }

    boolean isActive() {
        return root.getVisibility() == View.VISIBLE;
    }

    void start() {
        step = 0;
        root.setVisibility(View.VISIBLE);
        render();
    }

    void hide() {
        root.setVisibility(View.GONE);
    }

    void setProfile(DeviceProfile dp, String activeGame) {
        this.dp = dp;
        this.activeGame = activeGame == null ? "" : activeGame;
    }

    void onProfileLoaded() {
        if (isActive() && step == 2) render();
    }

    void onDebloatDone() {
        if (isActive() && step == 1) render();
    }

    private void render() {
        root.removeAllViews();
        TextView stepTv = ui.text(ui.str(R.string.wiz_step, step + 1, STEPS), Ui.C_MUTED, 12, true);
        stepTv.setPadding(0, 0, 0, ui.dp(6));
        root.addView(stepTv);

        wizPerm = ui.text("", Ui.C_MUTED, 12, false);
        wizPerm.setLineSpacing(0, 1.15f);
        wizPerm.setPadding(ui.dp(12), ui.dp(9), ui.dp(12), ui.dp(9));
        wizPerm.setBackground(ui.shapeBg(Ui.C_CARD, Ui.C_OUTLINE, 10));
        LinearLayout.LayoutParams permLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        permLp.setMargins(0, 0, 0, ui.dp(12));
        root.addView(wizPerm, permLp);
        ui.setPerm(wizPerm, Sh.binder(), Sh.ready());

        if (step == 0) {
            LinearLayout col = wizardCol();
            root.addView(col);
            col.addView(ui.centeredLogo(92));
            col.addView(wizTitle(ui.str(R.string.wiz_intro_title)));
            col.addView(wizBody(ui.str(R.string.wiz_intro_body)));
            wizAddButton(col, ui.str(R.string.wiz_start), true, this::startClicked);
            wizAddButton(col, ui.str(R.string.wiz_skip), false, this::confirmSkip);
        } else if (step == 1) {
            LinearLayout col = wizardCol();
            root.addView(col);
            col.addView(wizTitle(ui.str(R.string.wiz_debloat_title)));
            col.addView(wizBody(ui.str(R.string.wiz_debloat_body)));
            wizAddButton(col, ui.str(R.string.wiz_debloat_do), true, () -> listener.onDebloat());
            wizAddButton(col, ui.str(R.string.wiz_next), false, () -> { step = 2; render(); });
            wizAddButton(col, ui.str(R.string.wiz_back), false, () -> { step = 0; render(); });
        } else if (step == 2) {
            renderCaps();
        } else {
            LinearLayout col = wizardCol();
            root.addView(col);
            col.addView(wizTitle(ui.str(R.string.wiz_done_title)));
            col.addView(wizBody(ui.str(R.string.wiz_done_body)));
            wizAddButton(col, ui.str(R.string.wiz_done_go), true, () -> listener.onFinish(1));
            wizAddButton(col, ui.str(R.string.wiz_done_status), false, () -> listener.onFinish(0));
            wizAddButton(col, ui.str(R.string.wiz_back), false, () -> { step = 2; render(); });
        }
    }

    private void renderCaps() {
        LinearLayout col = wizardCol();
        root.addView(col);
        col.addView(wizTitle(ui.str(R.string.wiz_caps_title)));
        col.addView(wizBody(ui.str(R.string.wiz_caps_body)));
        if (!Sh.ready() || dp == null) {
            TextView wait = ui.text(ui.str(R.string.wiz_caps_wait), Ui.C_AMBER, 13, false);
            wait.setLineSpacing(0, 1.15f);
            wait.setPadding(0, 0, 0, ui.dp(12));
            col.addView(wait);
        } else {
            final DeviceProfile p = dp;
            TextView summary = ui.text(p.manufacturer + " " + p.model + " \u00b7 " + ui.skinLabel(p) + "\n"
                    + p.soc + " \u00b7 " + ui.str(R.string.ram_format, p.ramMb) + " \u00b7 "
                    + ui.str(R.string.android_format, p.androidRel, p.sdk) + "\n"
                    + ui.str(R.string.panel_format, p.panelMaxHz), Ui.C_MUTED, 13, false);
            summary.setLineSpacing(0, 1.15f);
            summary.setPadding(0, 0, 0, ui.dp(8));
            col.addView(summary);
            final LinearLayout capsBox = ui.page();
            col.addView(capsBox);
            capsBox.addView(ui.text(ui.str(R.string.wiz_caps_loading), Ui.C_MUTED, 13, false));
            final String fg = activeGame;
            listener.onCapabilities(p, fg, (si, no) -> {
                if (!isActive() || step != 2 || dp != p) return;
                capsBox.removeAllViews();
                capsBox.addView(ui.section(ui.str(R.string.cap_yes_header)));
                for (String s : si) capsBox.addView(capRow(true, s));
                if (!no.isEmpty()) {
                    capsBox.addView(ui.section(ui.str(R.string.cap_no_header)));
                    for (String s : no) capsBox.addView(capRow(false, s));
                }
            });
        }
        wizAddButton(col, ui.str(R.string.wiz_next), true, () -> { step = 3; render(); });
        wizAddButton(col, ui.str(R.string.wiz_back), false, () -> { step = 1; render(); });
    }

    private void startClicked() {
        if (Sh.ready()) {
            step = 1;
            render();
            return;
        }
        final boolean installed = ui.isShizukuInstalled();
        final boolean hasBinder = Sh.binder();
        LinearLayout box = ui.page();
        box.setPadding(ui.dp(24), ui.dp(8), ui.dp(24), ui.dp(4));
        String msg;
        if (!installed) {
            msg = ui.str(R.string.wiz_shizuku_body) + "\n\n" + ui.str(R.string.wiz_shizuku_not_installed);
        } else if (hasBinder) {
            msg = ui.str(R.string.wiz_shizuku_perm_body);
        } else {
            msg = ui.str(R.string.wiz_shizuku_body) + "\n\n" + ui.str(R.string.wiz_shizuku_installed_inactive);
        }
        TextView body = ui.text(msg, Ui.C_TEXT, 14, false);
        body.setLineSpacing(0, 1.15f);
        box.addView(body);
        final AlertDialog[] dlg = new AlertDialog[1];
        if (!installed) {
            Button btnInstall = ui.button(ui.str(R.string.wiz_btn_install_shizuku), true);
            LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            ilp.topMargin = ui.dp(14);
            btnInstall.setOnClickListener(v -> {
                if (dlg[0] != null) dlg[0].dismiss();
                listener.onInstallShizuku();
            });
            box.addView(btnInstall, ilp);
        }
        TextView link = ui.text(ui.str(installed ? R.string.wiz_link_guide : R.string.wiz_link_install_store), Ui.C_ACCENT, 14, true);
        link.setPaintFlags(link.getPaintFlags() | Paint.UNDERLINE_TEXT_FLAG);
        link.setPadding(0, ui.dp(14), 0, ui.dp(4));
        link.setOnClickListener(v -> {
            if (installed) ui.openUrl("https://shizuku.rikka.app/guide/setup/#start-via-wireless-debugging");
            else ui.openPlayStore(MainActivity.SHIZUKU_PKG);
        });
        box.addView(link);
        dlg[0] = new AlertDialog.Builder(ui.a)
                .setTitle(R.string.wiz_shizuku_title)
                .setView(box)
                .setPositiveButton(R.string.wiz_continue_anyway, (d, w) -> {
                    step = 1;
                    render();
                })
                .setNegativeButton(R.string.dlg_cancel, null)
                .show();
    }

    private void confirmSkip() {
        new AlertDialog.Builder(ui.a)
                .setTitle(R.string.skip_title)
                .setMessage(R.string.skip_msg)
                .setPositiveButton(R.string.skip_continue, null)
                .setNegativeButton(R.string.skip_confirm, (d, w) -> listener.onFinish(0))
                .show();
    }

    private LinearLayout wizardCol() {
        LinearLayout col = ui.page();
        col.setBackground(ui.shapeBg(Ui.C_CARD, Ui.C_OUTLINE, 16));
        col.setPadding(ui.dp(18), ui.dp(18), ui.dp(18), ui.dp(18));
        return col;
    }

    private View wizTitle(String title) {
        LinearLayout row = ui.row();
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.addView(ui.iconView(R.drawable.wrboost_glyph, 30, 30));
        TextView tv = ui.text(title, Ui.C_TEXT, 20, true);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        lp.setMargins(ui.dp(10), 0, 0, 0);
        row.addView(tv, lp);
        return row;
    }

    private TextView wizBody(String s) {
        TextView tv = ui.text(s, Ui.C_TEXT, 14, false);
        tv.setLineSpacing(0, 1.2f);
        tv.setPadding(0, ui.dp(10), 0, ui.dp(14));
        return tv;
    }

    private void wizAddButton(LinearLayout col, String label, boolean primary, Runnable action) {
        Button b = primary ? ui.button(label, true) : ui.buttonTonal(label);
        b.setOnClickListener(v -> action.run());
        col.addView(b, ui.lpBtn(ui.dp(8)));
    }

    private View capRow(boolean ok, String label) {
        LinearLayout row = ui.row();
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, ui.dp(5), 0, ui.dp(5));
        ImageView icon = ui.iconView(ok ? R.drawable.ic_check : R.drawable.ic_close, 16, 16);
        icon.setColorFilter(ok ? Ui.C_GREEN : Ui.C_MUTED);
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(ui.dp(16), ui.dp(16));
        ilp.setMargins(0, 0, ui.dp(10), 0);
        row.addView(icon, ilp);
        row.addView(ui.text(label, ok ? Ui.C_TEXT_2 : Ui.C_MUTED, 14, false),
                new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        return row;
    }
}
