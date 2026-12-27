package com.martin.wrboost;

import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

// Pestana Estado: tarjeta de perfil, acciones y lista de comprobaciones en vivo.
final class EstadoPage {
    interface Listener {
        void onApply();
        void onRestore();
        void onCloseApps();
        void onToggleDnd();
    }

    private final Ui ui;
    final LinearLayout root;
    private final TextView profileTitle, profileState;
    private final Button btnApply, btnRestore, btnDnd;
    private final LinearLayout statusRowsBox;
    private final Map<String, View[]> statusRows = new LinkedHashMap<>();
    private final Set<String> presentIds = new HashSet<>();
    private boolean dndOn = false;

    EstadoPage(Ui ui, Listener l) {
        this.ui = ui;
        root = ui.page();

        LinearLayout profileCard = ui.groupCard();
        profileCard.setPadding(ui.dp(16), ui.dp(16), ui.dp(16), ui.dp(16));
        profileTitle = ui.text("", Ui.C_TEXT, 16, true);
        profileCard.addView(profileTitle);
        profileState = ui.text("", Ui.C_MUTED, 12, true);
        profileState.setPadding(0, ui.dp(4), 0, ui.dp(12));
        profileCard.addView(profileState);
        btnApply = ui.button(ui.str(R.string.btn_apply_changes), true);
        btnApply.setOnClickListener(v -> l.onApply());
        profileCard.addView(btnApply, ui.lpBtn(0));
        root.addView(profileCard, ui.lpBtn(ui.dp(12)));

        LinearLayout utilRow = ui.row();
        Button btnBg = ui.buttonTonal(ui.str(R.string.btn_bg_apps));
        btnBg.setOnClickListener(v -> l.onCloseApps());
        btnDnd = ui.buttonTonal(ui.str(R.string.btn_dnd_on));
        btnDnd.setOnClickListener(v -> l.onToggleDnd());
        LinearLayout.LayoutParams half = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        half.setMargins(0, 0, ui.dp(4), 0);
        utilRow.addView(btnBg, half);
        LinearLayout.LayoutParams half2 = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        half2.setMargins(ui.dp(4), 0, 0, 0);
        utilRow.addView(btnDnd, half2);
        root.addView(utilRow, ui.lpBtn(ui.dp(12)));

        btnRestore = ui.buttonDanger(ui.str(R.string.btn_restore));
        btnRestore.setOnClickListener(v -> l.onRestore());
        root.addView(btnRestore, ui.lpBtn(ui.dp(4)));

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
        if (profileState.getCurrentTextColor() != stateColor) profileState.setTextColor(stateColor);
        ui.setTxt(btnApply, applyLabel);
        btnRestore.setVisibility(restoreVisible ? View.VISIBLE : View.GONE);
    }

    void resetRows() {
        statusRowsBox.removeAllViews();
        statusRows.clear();
        presentIds.clear();
        View[] wait = ui.addCheckRow(statusRowsBox, statusRows, "wait", ui.str(R.string.row_wait), ui.str(R.string.desc_wait));
        ui.setCheckRow(wait, Ui.ST_INFO, ui.str(R.string.none_dash));
    }

    // Devuelve si DND quedo activo segun los checks.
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
            e.getValue()[2].setVisibility(presentIds.contains(e.getKey()) ? View.VISIBLE : View.GONE);
        }
        ui.setTxt(btnDnd, ui.str(dndOn ? R.string.btn_dnd_off : R.string.btn_dnd_on));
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

    boolean isDndOn() {
        return dndOn;
    }
}
