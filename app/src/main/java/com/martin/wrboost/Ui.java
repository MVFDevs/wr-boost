package com.martin.wrboost;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.net.Uri;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.util.Locale;
import java.util.Map;

// Helpers visuales y de formato compartidos por las pantallas (paleta, botones, tarjetas, filas).
final class Ui {
    static final int ST_OK = 0, ST_BAD = 1, ST_INFO = 2;

    static final int C_BG = 0xFF0B1015;
    static final int C_CARD = 0xFF121A22;
    static final int C_CARD_2 = 0xFF18222C;
    static final int C_CARD_SEL = 0xFF1C2A36;
    static final int C_OUTLINE = 0xFF243240;
    static final int C_OUTLINE_SEL = 0xFF3A4D5E;
    static final int C_TEXT = 0xFFECF2F8;
    static final int C_TEXT_2 = 0xFFB3C2D1;
    static final int C_MUTED = 0xFF8FA1B3;
    static final int C_GREEN = 0xFF4CC38A;
    static final int C_RED = 0xFFF2776E;
    static final int C_AMBER = 0xFFE8A33D;
    static final int C_AMBER_BG = 0xFF241D12;
    static final int C_AMBER_OUTLINE = 0xFF4A3A1F;
    static final int C_ACCENT = 0xFF4AC5F2;

    private static final Typeface MEDIUM = Typeface.create("sans-serif-medium", Typeface.NORMAL);

    final Activity a;

    Ui(Activity a) {
        this.a = a;
    }

    int dp(int v) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, a.getResources().getDisplayMetrics()));
    }

    String str(int res) {
        return a.getString(res);
    }

    String str(int res, Object... args) {
        return a.getString(res, args);
    }

    void toast(int res) {
        Toast.makeText(a, res, Toast.LENGTH_SHORT).show();
    }

    void toastLong(int res) {
        Toast.makeText(a, res, Toast.LENGTH_LONG).show();
    }

    void toastLongMsg(CharSequence msg) {
        Toast.makeText(a, msg, Toast.LENGTH_LONG).show();
    }

    void setTxt(TextView tv, CharSequence s) {
        if (tv == null || s == null) return;
        CharSequence cur = tv.getText();
        if (cur != null && cur.toString().contentEquals(s)) return;
        tv.setText(s);
    }

    void setTxt(TextView tv, int res) {
        setTxt(tv, str(res));
    }

    void setPerm(TextView tv, boolean bind, boolean ready) {
        if (tv == null) return;
        setTxt(tv, str(ready ? R.string.shizuku_ok : (bind ? R.string.shizuku_perm : R.string.shizuku_off)));
        int color = ready ? C_MUTED : C_AMBER;
        if (tv.getCurrentTextColor() != color) tv.setTextColor(color);
    }

    TextView text(String s, int color, float sp, boolean bold) {
        TextView tv = new TextView(a);
        tv.setText(s);
        tv.setTextColor(color);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        if (bold) tv.setTypeface(MEDIUM);
        return tv;
    }

    LinearLayout page() {
        LinearLayout p = new LinearLayout(a);
        p.setOrientation(LinearLayout.VERTICAL);
        return p;
    }

    LinearLayout row() {
        LinearLayout p = new LinearLayout(a);
        p.setOrientation(LinearLayout.HORIZONTAL);
        return p;
    }

    TextView section(String label) {
        TextView tv = text(label, C_MUTED, 12, true);
        tv.setPadding(0, dp(24), 0, dp(8));
        return tv;
    }

    LinearLayout.LayoutParams lpBtn(int bottom) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 0, 0, bottom);
        return lp;
    }

    GradientDrawable shapeBg(int fill, int stroke, float radiusDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(fill);
        g.setCornerRadius(dp((int) radiusDp));
        if (stroke != 0) g.setStroke(dp(1), stroke);
        return g;
    }

    Drawable ripple(int rippleColor, int fill, int stroke, float radiusDp) {
        return new RippleDrawable(ColorStateList.valueOf(rippleColor),
                shapeBg(fill, stroke, radiusDp), shapeBg(Color.WHITE, 0, radiusDp));
    }

    LinearLayout groupCard() {
        LinearLayout g = page();
        g.setBackground(shapeBg(C_CARD, C_OUTLINE, 14));
        g.setClipToOutline(true);
        return g;
    }

    GradientDrawable circleBg(int color) {
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColor(color);
        return g;
    }

    Drawable rowPressBg() {
        return new RippleDrawable(ColorStateList.valueOf(0x33FFFFFF), null, shapeBg(Color.WHITE, 0, 10));
    }

    Button baseButton(String label, int fill, int stroke, int textColor, int rippleColor) {
        Button b = new Button(a);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        b.setTypeface(MEDIUM);
        b.setTextColor(textColor);
        b.setBackground(ripple(rippleColor, fill, stroke, 10));
        b.setPadding(dp(16), dp(12), dp(16), dp(12));
        b.setMinHeight(dp(48));
        b.setStateListAnimator(null);
        return b;
    }

    Button button(String label, boolean primary) {
        return baseButton(label, C_TEXT, 0, C_BG, 0x22000000);
    }

    Button buttonTonal(String label) {
        return baseButton(label, C_CARD_2, C_OUTLINE, C_TEXT, 0x33FFFFFF);
    }

    Button buttonDanger(String label) {
        return baseButton(label, C_CARD, C_OUTLINE, C_RED, 0x22F2776E);
    }

    void addDivider(LinearLayout parent) {
        if (parent.getChildCount() == 0) return;
        View d = new View(a);
        d.setBackgroundColor(0xFF1C2833);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(1));
        lp.setMargins(dp(16), 0, dp(16), 0);
        parent.addView(d, lp);
    }

    LinearLayout actionRow(String label, String sub, int labelColor, View trailing, Runnable action) {
        LinearLayout row = new LinearLayout(a);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(dp(56));
        row.setPadding(dp(16), dp(12), dp(12), dp(12));
        row.setBackground(rowPressBg());
        LinearLayout col = page();
        col.addView(text(label, labelColor, 14, true));
        if (sub != null && !sub.isEmpty()) {
            TextView s = text(sub, C_MUTED, 12, false);
            s.setPadding(0, dp(2), 0, 0);
            col.addView(s);
        }
        row.addView(col, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        if (trailing != null) {
            LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            tlp.setMargins(dp(8), 0, 0, 0);
            row.addView(trailing, tlp);
        }
        row.setOnClickListener(v -> {
            if (v.isEnabled()) action.run();
        });
        return row;
    }

    LinearLayout addActionRow(LinearLayout parent, String label, String sub, int labelColor, Runnable action) {
        addDivider(parent);
        ImageView chev = iconView(R.drawable.ic_chevron, 18, 18);
        chev.setColorFilter(C_MUTED);
        LinearLayout row = actionRow(label, sub, labelColor, chev, action);
        parent.addView(row);
        return row;
    }

    LinearLayout addValueRow(LinearLayout parent, String label, String sub, int labelColor,
                             View valueView, Runnable action) {
        addDivider(parent);
        LinearLayout row = actionRow(label, sub, labelColor, valueView, action);
        parent.addView(row);
        return row;
    }

    ImageView iconView(int res, int widthDp, int heightDp) {
        ImageView iv = new ImageView(a);
        iv.setImageResource(res);
        iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        iv.setLayoutParams(new LinearLayout.LayoutParams(dp(widthDp), dp(heightDp)));
        return iv;
    }

    ImageView centeredLogo(int heightDp) {
        ImageView iv = new ImageView(a);
        iv.setImageResource(R.drawable.wrboost_logo);
        iv.setAdjustViewBounds(true);
        iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        float ratio = 3.6f;
        try {
            Drawable d = a.getResources().getDrawable(R.drawable.wrboost_logo, null);
            if (d != null && d.getIntrinsicHeight() > 0) {
                ratio = d.getIntrinsicWidth() / (float) d.getIntrinsicHeight();
            }
        } catch (Throwable ignored) {}
        int screenDp = Math.round(a.getResources().getDisplayMetrics().widthPixels
                / a.getResources().getDisplayMetrics().density);
        int availDp = Math.max(120, Math.min(screenDp, 820) - 72);
        int h = Math.min(heightDp, Math.max(40, (int) (availDp / ratio)));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, dp(h));
        lp.gravity = Gravity.CENTER_HORIZONTAL;
        lp.setMargins(0, dp(4), 0, dp(8));
        iv.setLayoutParams(lp);
        return iv;
    }

    View[] addCheckRow(LinearLayout parent, Map<String, View[]> map, String key, String label, String desc) {
        LinearLayout row = new LinearLayout(a);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBackground(shapeBg(C_CARD, C_OUTLINE, 12));
        row.setPadding(dp(12), dp(12), dp(12), dp(12));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 0, 0, dp(8));

        ImageView icon = iconView(R.drawable.ic_dot, 18, 18);
        icon.setColorFilter(C_MUTED);
        LinearLayout.LayoutParams iconLp = new LinearLayout.LayoutParams(dp(18), dp(18));
        iconLp.setMargins(0, 0, dp(8), 0);
        row.addView(icon, iconLp);

        LinearLayout texts = page();
        texts.addView(text(label, C_TEXT_2, 14, false));
        if (desc != null && !desc.isEmpty()) {
            TextView d = text(desc, C_MUTED, 12, false);
            d.setLineSpacing(0, 1.15f);
            d.setPadding(0, dp(2), 0, 0);
            texts.addView(d);
        }
        row.addView(texts, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        TextView value = text("", C_TEXT, 14, true);
        value.setGravity(Gravity.END);
        value.setFontFeatureSettings("tnum");
        LinearLayout.LayoutParams valueLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        valueLp.setMargins(dp(12), 0, 0, 0);
        row.addView(value, valueLp);

        parent.addView(row, lp);
        View[] arr = new View[]{icon, value, row};
        map.put(key, arr);
        return arr;
    }

    void setCheckRow(View[] arr, int state, String valueText) {
        if (arr == null) return;
        ImageView icon = (ImageView) arr[0];
        TextView value = (TextView) arr[1];
        Object tag = icon.getTag();
        if (tag == null || (Integer) tag != state) {
            int res, color;
            if (state == ST_OK) {
                res = R.drawable.ic_check;
                color = C_GREEN;
            } else if (state == ST_BAD) {
                res = R.drawable.ic_close;
                color = C_RED;
            } else {
                res = R.drawable.ic_dot;
                color = C_MUTED;
            }
            icon.setImageResource(res);
            icon.setColorFilter(color);
            icon.setTag(state);
        }
        setTxt(value, valueText);
    }

    View capRow(boolean ok, String label) {
        LinearLayout row = row();
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(4), 0, dp(4));
        ImageView icon = iconView(ok ? R.drawable.ic_check : R.drawable.ic_close, 16, 16);
        icon.setColorFilter(ok ? C_GREEN : C_MUTED);
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(dp(16), dp(16));
        ilp.setMargins(0, 0, dp(8), 0);
        row.addView(icon, ilp);
        row.addView(text(label, ok ? C_TEXT_2 : C_MUTED, 14, false),
                new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        return row;
    }

    String skinLabel(DeviceProfile p) {
        switch (p.oem) {
            case "OPLUS": return str(R.string.skin_oplus);
            case "XIAOMI": return str(R.string.skin_xiaomi);
            case "SAMSUNG": return str(R.string.skin_samsung);
            case "GOOGLE": return str(R.string.skin_google);
            default: return str(R.string.skin_aosp);
        }
    }

    String fmtMb(int mb) {
        if (mb >= 1024) return String.format(Locale.US, "%.1f GB", mb / 1024.0);
        return mb + " MB";
    }

    String thermalName(int t) {
        int res;
        switch (t) {
            case 0: res = R.string.thermal_0; break;
            case 1: res = R.string.thermal_1; break;
            case 2: res = R.string.thermal_2; break;
            case 3: res = R.string.thermal_3; break;
            case 4: res = R.string.thermal_4; break;
            default: return String.valueOf(t);
        }
        return str(res);
    }

    String versionInstalada() {
        try {
            String v = a.getPackageManager().getPackageInfo(a.getPackageName(), 0).versionName;
            return v == null ? "" : v;
        } catch (Throwable t) {
            return "";
        }
    }

    boolean isShizukuInstalled() {
        try {
            a.getPackageManager().getPackageInfo(MainActivity.SHIZUKU_PKG, 0);
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    void openUrl(String url) {
        try {
            a.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (Throwable t) {
            toast(R.string.toast_no_link);
        }
    }

    void openPlayStore(String pkg) {
        try {
            a.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=" + pkg)));
        } catch (Throwable t) {
            openUrl("https://play.google.com/store/apps/details?id=" + pkg);
        }
    }

    void openShizuku() {
        Intent i = a.getPackageManager().getLaunchIntentForPackage(MainActivity.SHIZUKU_PKG);
        if (i != null) {
            try {
                a.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                return;
            } catch (Throwable ignored) {}
        }
        openPlayStore(MainActivity.SHIZUKU_PKG);
    }
}
