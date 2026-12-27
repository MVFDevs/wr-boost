package com.martin.wrboost;

import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

// Destino principal: perfil + presets + acciones + estado en una sola pantalla.
final class OptimizarPage {
    interface Listener {
        void onApply();
        void onRestore();
        void onCloseApps();
        void onToggleDnd();
        void onPresetSelected(int preset);
        void onScaleChanged(float scale, boolean commit);
    }

    private final Ui ui;
    private final Listener listener;
    final LinearLayout root;
    private final TextView profileTitle, profileState, btnDnd;
    private final View profileDot;
    private final Button btnApply, btnRestore;
    private final LinearLayout presetsBox, statusRowsBox;
    private final Map<String, View[]> statusRows = new LinkedHashMap<>();
    private final Set<String> presentIds = new HashSet<>();
    private boolean dndOn = false;
    private float escalaActual = 0.70f;

    OptimizarPage(Ui ui, Listener l) {
        this.ui = ui;
        this.listener = l;
        root = ui.page();

        LinearLayout profileCard = ui.groupCard();
        profileCard.setPadding(ui.dp(16), ui.dp(16), ui.dp(16), ui.dp(16));
        profileTitle = ui.text("", Ui.C_TEXT, 20, true);
        profileCard.addView(profileTitle);

        LinearLayout stateRow = ui.row();
        stateRow.setGravity(Gravity.CENTER_VERTICAL);
        stateRow.setPadding(0, ui.dp(4), 0, ui.dp(12));
        profileDot = new View(ui.a);
        LinearLayout.LayoutParams dotLp = new LinearLayout.LayoutParams(ui.dp(8), ui.dp(8));
        dotLp.setMargins(0, 0, ui.dp(8), 0);
        profileDot.setBackground(ui.circleBg(Ui.C_AMBER));
        stateRow.addView(profileDot, dotLp);
        profileState = ui.text("", Ui.C_TEXT_2, 12, true);
        stateRow.addView(profileState);
        profileCard.addView(stateRow);

        btnApply = ui.button(ui.str(R.string.btn_apply_changes), true);
        btnApply.setOnClickListener(v -> listener.onApply());
        profileCard.addView(btnApply, ui.lpBtn(0));
        root.addView(profileCard, ui.lpBtn(ui.dp(12)));

        LinearLayout utilRow = ui.row();
        Button btnBg = ui.buttonTonal(ui.str(R.string.btn_bg_apps));
        btnBg.setOnClickListener(v -> listener.onCloseApps());
        btnDnd = ui.buttonTonal(ui.str(R.string.btn_dnd_on));
        btnDnd.setOnClickListener(v -> listener.onToggleDnd());
        LinearLayout.LayoutParams half = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        half.setMargins(0, 0, ui.dp(4), 0);
        utilRow.addView(btnBg, half);
        LinearLayout.LayoutParams half2 = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        half2.setMargins(ui.dp(4), 0, 0, 0);
        utilRow.addView(btnDnd, half2);
        root.addView(utilRow, ui.lpBtn(ui.dp(12)));

        btnRestore = ui.buttonDanger(ui.str(R.string.btn_restore));
        btnRestore.setOnClickListener(v -> listener.onRestore());
        root.addView(btnRestore, ui.lpBtn(ui.dp(4)));

        presetsBox = ui.page();
        root.addView(presetsBox);

        root.addView(ui.section(ui.str(R.string.section_status)));
        statusRowsBox = ui.page();
        root.addView(statusRowsBox);
        resetRows();
    }

    void setApplyEnabled(boolean enabled) {
        btnApply.setEnabled(enabled);
    }

    void setRestoreEnabled(boolean enabled) {
        btnRestore.setEnabled(enabled);
    }

    void updateProfile(String title, String state, int stateColor, String applyLabel, boolean restoreVisible) {
        ui.setTxt(profileTitle, title);
        ui.setTxt(profileState, state);
        profileDot.setBackground(ui.circleBg(stateColor));
        ui.setTxt(btnApply, applyLabel);
        btnRestore.setVisibility(restoreVisible ? View.VISIBLE : View.GONE);
    }

    void renderProfiles(DeviceProfile dp, Juegos.Juego game, int activePreset, float escalaActiva) {
        escalaActual = escalaActiva;
        presetsBox.removeAllViews();
        String gameLabel = game != null ? game.label : "Wild Rift";
        presetsBox.addView(ui.section(ui.str(R.string.section_presets, gameLabel)));

        if (game == null || dp == null) {
            LinearLayout card = ui.groupCard();
            card.setPadding(ui.dp(16), ui.dp(16), ui.dp(16), ui.dp(16));
            TextView msg = ui.text(ui.str(R.string.no_games), Ui.C_MUTED, 13, false);
            msg.setLineSpacing(0, 1.2f);
            card.addView(msg);
            presetsBox.addView(card, ui.lpBtn(0));
            return;
        }

        LinearLayout card = ui.groupCard();
        // Padding 6 + filas con radio 8 = radio exterior 14; la seleccion queda inscrita sin tapar el borde.
        card.setPadding(ui.dp(6), ui.dp(6), ui.dp(6), ui.dp(6));
        for (int p : Cat.PRESETS) {
            final int preset = p;
            boolean supported = Cat.presetSoportado(dp, preset);
            boolean selected = preset == activePreset;
            String detail = supported
                    ? ui.str(R.string.preset_detail, preset, Cat.fmtEscala(Cat.escala(preset)), Cat.uiHz(dp, preset))
                    : ui.str(R.string.preset_unsupported, dp.panelMaxHz);
            LinearLayout row = ui.row();
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(ui.dp(10), ui.dp(12), ui.dp(10), ui.dp(12));
            row.setBackground(selected
                    ? ui.ripple(0x22FFFFFF, Ui.C_CARD_SEL, 0, 8)
                    : ui.ripple(0x22FFFFFF, 0, 0, 8));
            row.setEnabled(supported);
            row.setAlpha(supported ? 1f : 0.5f);

            View dot = new View(ui.a);
            dot.setBackground(radioDot(selected));
            LinearLayout.LayoutParams dotLp = new LinearLayout.LayoutParams(ui.dp(12), ui.dp(12));
            dotLp.setMargins(0, 0, ui.dp(12), 0);
            row.addView(dot, dotLp);

            LinearLayout texts = ui.page();
            texts.addView(ui.text(ui.str(Cat.presetNombreRes(preset)), Ui.C_TEXT, 15, true));
            TextView tDetail = ui.text(detail, selected ? Ui.C_TEXT_2 : Ui.C_MUTED, 12, false);
            tDetail.setPadding(0, ui.dp(2), 0, 0);
            texts.addView(tDetail);
            row.addView(texts, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

            row.setOnClickListener(v -> {
                if (supported) listener.onPresetSelected(preset);
            });
            card.addView(row);
        }

        if (dp.cmdGameInterventions && dp.downscaleOpciones.length > 1) {
            final float[] opts = dp.downscaleOpciones;
            LinearLayout box = ui.page();
            box.setPadding(ui.dp(10), ui.dp(16), ui.dp(10), ui.dp(12));

            LinearLayout head = ui.row();
            head.setGravity(Gravity.CENTER_VERTICAL);
            head.addView(ui.text(ui.str(R.string.scale_title), Ui.C_TEXT_2, 14, false),
                    new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            final TextView val = ui.text("", Ui.C_ACCENT, 15, true);
            val.setFontFeatureSettings("tnum");
            head.addView(val);
            box.addView(head);

            SeekBar sb = new SeekBar(ui.a);
            sb.setMax(opts.length - 1);
            int idx = 0;
            for (int i = 0; i < opts.length; i++) {
                if (Math.abs(opts[i] - escalaActual) < 0.001f) idx = i;
            }
            sb.setProgress(idx);
            val.setText(ui.str(R.string.scale_value, Cat.fmtEscala(opts[idx]), Math.round(opts[idx] * 100)));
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
            card.addView(box);
        }
        presetsBox.addView(card, ui.lpBtn(0));

        TextView note = ui.text(ui.str(dp.cmdGame ? R.string.note_preset_start : R.string.note_ingame), Ui.C_MUTED, 12, false);
        note.setPadding(0, ui.dp(8), 0, 0);
        note.setLineSpacing(0, 1.15f);
        presetsBox.addView(note);
    }

    private GradientDrawable radioDot(boolean selected) {
        GradientDrawable dg = new GradientDrawable();
        dg.setShape(GradientDrawable.OVAL);
        dg.setColor(selected ? Ui.C_ACCENT : 0x00000000);
        dg.setStroke(ui.dp(1), selected ? Ui.C_ACCENT : Ui.C_OUTLINE);
        return dg;
    }

    void resetRows() {
        statusRowsBox.removeAllViews();
        statusRows.clear();
        presentIds.clear();
        View[] wait = ui.addCheckRow(statusRowsBox, statusRows, "wait", ui.str(R.string.row_wait), ui.str(R.string.desc_wait));
        ui.setCheckRow(wait, Ui.ST_INFO, ui.str(R.string.none_dash));
    }

    boolean showChecks(List<Cat.Check> checks) {
        presentIds.clear();
        dndOn = false;
        for (Cat.Check ch : checks) {
            presentIds.add(ch.id);
            if ("dnd".equals(ch.id) && ch.estado == Cat.OK) dndOn = true;
            View[] arr = statusRows.get(ch.id);
            if (arr == null) {
                arr = ui.addCheckRow(statusRowsBox, statusRows, ch.id, ch.titulo, descFor(ch.id));
            } else {
                LinearLayout texts = (LinearLayout) ((LinearLayout) arr[2]).getChildAt(1);
                TextView label = (TextView) texts.getChildAt(0);
                if (!ch.titulo.contentEquals(label.getText())) label.setText(ch.titulo);
            }
            int st = ch.estado == Cat.OK ? Ui.ST_OK : (ch.estado == Cat.BAD ? Ui.ST_BAD : Ui.ST_INFO);
            ui.setCheckRow(arr, st, ch.valor);
        }
        for (Map.Entry<String, View[]> e : statusRows.entrySet()) {
            View row = e.getValue()[2];
            int vis = presentIds.contains(e.getKey()) ? View.VISIBLE : View.GONE;
            if (row.getVisibility() != vis) row.setVisibility(vis);
        }
        ui.setTxt(btnDnd, ui.str(dndOn ? R.string.btn_dnd_off : R.string.btn_dnd_on));
        return dndOn;
    }

    boolean isDndOn() {
        return dndOn;
    }

    private String descFor(String id) {
        switch (id) {
            case "red": return ui.str(R.string.desc_red);
            case "mob": return ui.str(R.string.desc_mob);
            case "anim": return ui.str(R.string.desc_anim);
            case "match": return ui.str(R.string.desc_match);
            case "refresh": return ui.str(R.string.desc_refresh);
            case "shelf": return ui.str(R.string.desc_shelf);
            case "net": return ui.str(R.string.desc_net);
            case "hp": return ui.str(R.string.desc_hp);
            case "dnd": return ui.str(R.string.desc_dnd);
            case "game": return ui.str(R.string.desc_game);
            case "gnone": return ui.str(R.string.desc_gnone);
            case "gmode": return ui.str(R.string.desc_gmode);
            case "gcfg": return ui.str(R.string.desc_gcfg);
            case "ghint": return ui.str(R.string.desc_ghint);
            default: return "";
        }
    }
}
