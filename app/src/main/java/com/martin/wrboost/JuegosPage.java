package com.martin.wrboost;

import android.content.SharedPreferences;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;

import java.util.List;

// Pestana Juegos: juego compatible, perfiles (presets), barra de escala y aviso de aplicar.
final class JuegosPage {
    interface Listener {
        void onSelectGame(String pkg);
        void onPresetSelected(int preset);
        void onScaleChanged(float scale, boolean commit);
        void onApplyNow();
    }

    private final Ui ui;
    private final SharedPreferences prefs;
    private final Listener listener;
    private final LinearLayout gamesBox, presetsBox;
    private final TextView presetTitle, gamesNote, applyHint;
    private final Button btnApplyNow;
    private float escalaActual = 0.70f;

    JuegosPage(Ui ui, SharedPreferences prefs, Listener l) {
        this.ui = ui;
        this.prefs = prefs;
        this.listener = l;
        LinearLayout root = ui.page();

        root.addView(ui.centeredLogo(68));
        root.addView(ui.section(ui.str(R.string.section_games)));
        gamesBox = ui.page();
        root.addView(gamesBox);

        presetTitle = ui.section("");
        root.addView(presetTitle);
        presetsBox = ui.page();
        root.addView(presetsBox);

        gamesNote = ui.text("", Ui.C_MUTED, 12, false);
        gamesNote.setPadding(0, ui.dp(8), 0, 0);
        gamesNote.setLineSpacing(0, 1.15f);
        root.addView(gamesNote);

        applyHint = ui.text("", Ui.C_AMBER, 13, true);
        applyHint.setLineSpacing(0, 1.15f);
        applyHint.setVisibility(View.GONE);
        LinearLayout.LayoutParams hintLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        hintLp.topMargin = ui.dp(12);
        root.addView(applyHint, hintLp);

        btnApplyNow = ui.button(ui.str(R.string.btn_apply_now), true);
        btnApplyNow.setVisibility(View.GONE);
        btnApplyNow.setOnClickListener(v -> l.onApplyNow());
        LinearLayout.LayoutParams applyLp = ui.lpBtn(ui.dp(6));
        applyLp.topMargin = ui.dp(10);
        root.addView(btnApplyNow, applyLp);

        this.root = root;
    }

    final LinearLayout root;

    void setApplyEnabled(boolean enabled) {
        btnApplyNow.setEnabled(enabled);
    }

    void rebuild(List<Juegos.Juego> games, String activeGame, DeviceProfile dp, int activePreset, float escalaActiva) {
        escalaActual = escalaActiva;
        gamesBox.removeAllViews();
        if (games.isEmpty()) {
            TextView empty = ui.text(ui.str(R.string.no_games), Ui.C_MUTED, 13, false);
            empty.setPadding(0, ui.dp(4), 0, ui.dp(4));
            gamesBox.addView(empty);
        } else {
            for (Juegos.Juego g : games) gamesBox.addView(gameRow(g, activeGame));
        }
        Juegos.Juego sel = null;
        for (Juegos.Juego g : games) if (g.pkg.equals(activeGame)) sel = g;
        rebuildPresets(sel, dp, activeGame, activePreset, escalaActiva);
    }

    void updateHint(boolean hasGame, boolean pending) {
        if (applyHint == null || btnApplyNow == null) return;
        if (!hasGame) {
            applyHint.setVisibility(View.GONE);
            btnApplyNow.setVisibility(View.GONE);
            return;
        }
        applyHint.setVisibility(View.VISIBLE);
        applyHint.setPadding(ui.dp(12), ui.dp(10), ui.dp(12), ui.dp(10));
        if (pending) {
            applyHint.setText(R.string.apply_hint_pending);
            applyHint.setTextColor(Ui.C_AMBER);
            applyHint.setBackground(ui.shapeBg(Ui.C_AMBER_BG, Ui.C_AMBER_OUTLINE, 12));
            btnApplyNow.setVisibility(View.VISIBLE);
        } else {
            applyHint.setText(R.string.apply_hint_ok);
            applyHint.setTextColor(Ui.C_MUTED);
            applyHint.setBackground(ui.shapeBg(Ui.C_CARD, Ui.C_OUTLINE, 12));
            btnApplyNow.setVisibility(View.GONE);
        }
    }

    private View gameRow(Juegos.Juego g, String activeGame) {
        boolean sel = g.pkg.equals(activeGame);
        LinearLayout row = ui.row();
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBackground(sel ? ui.shapeBg(Ui.C_CARD_SEL, Ui.C_OUTLINE_SEL, 14)
                : ui.shapeBg(Ui.C_CARD, Ui.C_OUTLINE, 14));
        row.setPadding(ui.dp(12), ui.dp(12), ui.dp(14), ui.dp(12));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 0, 0, ui.dp(6));

        row.addView(ui.iconView(R.drawable.wrboost_glyph, 30, 30));
        LinearLayout col = ui.page();
        col.addView(ui.text(g.label, Ui.C_TEXT, 15, true));
        col.addView(ui.text(g.pkg, Ui.C_MUTED, 12, false));
        LinearLayout.LayoutParams colLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        colLp.setMargins(ui.dp(10), 0, 0, 0);
        row.addView(col, colLp);

        int gp = prefs.getInt("preset:" + g.pkg, 60);
        TextView right = ui.text(ui.str(Cat.presetNombreRes(gp)), sel ? Ui.C_ACCENT : Ui.C_MUTED, 12, true);
        row.addView(right);
        row.setLayoutParams(lp);
        return row;
    }

    private void rebuildPresets(Juegos.Juego g, DeviceProfile dp, String activeGame, int activePreset, float escalaActiva) {
        presetsBox.removeAllViews();
        if (g == null || dp == null) {
            presetTitle.setVisibility(View.GONE);
            gamesNote.setVisibility(View.GONE);
            return;
        }
        presetTitle.setVisibility(View.VISIBLE);
        gamesNote.setVisibility(View.VISIBLE);
        presetTitle.setText(ui.str(R.string.section_presets, g.label));
        gamesNote.setText(dp.cmdGame ? R.string.note_preset_start : R.string.note_ingame);

        for (int p : Cat.PRESETS) {
            final int preset = p;
            boolean supported = Cat.presetSoportado(dp, preset);
            boolean selected = preset == activePreset;
            String detail = supported
                    ? ui.str(R.string.preset_detail, preset, Cat.fmtEscala(Cat.escala(preset)), Cat.uiHz(dp, preset))
                    : ui.str(R.string.preset_unsupported, dp.panelMaxHz);
            LinearLayout card = ui.row();
            card.setGravity(Gravity.CENTER_VERTICAL);
            card.setPadding(ui.dp(14), ui.dp(12), ui.dp(14), ui.dp(12));
            card.setBackground(selected
                    ? ui.ripple(0x33FFFFFF, Ui.C_CARD_SEL, Ui.C_OUTLINE_SEL, 14)
                    : ui.ripple(0x22FFFFFF, Ui.C_CARD, Ui.C_OUTLINE, 14));
            card.setEnabled(supported);
            card.setAlpha(supported ? 1f : 0.5f);

            LinearLayout texts = ui.page();
            texts.addView(ui.text(ui.str(Cat.presetNombreRes(preset)), selected ? Ui.C_ACCENT : Ui.C_TEXT, 15, true));
            TextView tDetail = ui.text(detail, selected ? Ui.C_TEXT_2 : Ui.C_MUTED, 12, false);
            tDetail.setPadding(0, ui.dp(2), 0, 0);
            texts.addView(tDetail);
            card.addView(texts, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

            View dot = new View(ui.a);
            GradientDrawable dg = new GradientDrawable();
            dg.setShape(GradientDrawable.OVAL);
            dg.setColor(selected ? Ui.C_ACCENT : 0x00000000);
            dg.setStroke(ui.dp(1), selected ? Ui.C_ACCENT : Ui.C_OUTLINE);
            dot.setBackground(dg);
            LinearLayout.LayoutParams dotLp = new LinearLayout.LayoutParams(ui.dp(14), ui.dp(14));
            dotLp.setMargins(ui.dp(10), 0, 0, 0);
            card.addView(dot, dotLp);

            card.setOnClickListener(v -> {
                if (!supported) return;
                listener.onPresetSelected(preset);
            });
            LinearLayout.LayoutParams cardLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            cardLp.setMargins(0, 0, 0, ui.dp(8));
            presetsBox.addView(card, cardLp);
        }

        if (dp.cmdGameInterventions && dp.downscaleOpciones.length > 1) {
            final float[] opts = dp.downscaleOpciones;
            LinearLayout box = ui.page();
            box.setBackground(ui.shapeBg(Ui.C_CARD, Ui.C_OUTLINE, 14));
            box.setPadding(ui.dp(14), ui.dp(12), ui.dp(14), ui.dp(12));
            LinearLayout.LayoutParams boxLp = ui.lpBtn(ui.dp(6));
            boxLp.topMargin = ui.dp(4);

            LinearLayout head = ui.row();
            head.setGravity(Gravity.CENTER_VERTICAL);
            head.addView(ui.text(ui.str(R.string.scale_title), Ui.C_TEXT_2, 14, false),
                    new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            final TextView val = ui.text("", Ui.C_ACCENT, 15, true);
            head.addView(val);
            box.addView(head);

            SeekBar sb = new SeekBar(ui.a);
            sb.setMax(opts.length - 1);
            int idx = 0;
            for (int i = 0; i < opts.length; i++) {
                if (Math.abs(opts[i] - escalaActual) < 0.001f) idx = i;
            }
            sb.setProgress(idx);
            val.setText(ui.a.getString(R.string.scale_value, Cat.fmtEscala(opts[idx]), Math.round(opts[idx] * 100)));
            sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                @Override
                public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                    escalaActual = opts[progress];
                    val.setText(ui.str(R.string.scale_value, Cat.fmtEscala(escalaActual), Math.round(escalaActual * 100)));
                    if (fromUser) listener.onScaleChanged(escalaActual, false);
                }

                @Override
                public void onStartTrackingTouch(SeekBar seekBar) {}

                @Override
                public void onStopTrackingTouch(SeekBar seekBar) {
                    listener.onScaleChanged(escalaActual, true);
                }
            });
            box.addView(sb);

            float paso = opts.length > 1 ? opts[1] - opts[0] : 0.05f;
            TextView rango = ui.text(ui.str(R.string.scale_range,
                    Cat.fmtEscala(opts[0]), Cat.fmtEscala(opts[opts.length - 1]), Cat.fmtEscala(paso)), Ui.C_MUTED, 12, false);
            box.addView(rango);
            presetsBox.addView(box, boxLp);
        }
    }
}
