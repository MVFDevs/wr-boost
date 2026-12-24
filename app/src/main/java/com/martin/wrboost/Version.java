package com.martin.wrboost;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class Version {
    private Version() {}

    static int[] parse(String v) {
        int[] out = new int[3];
        if (v == null) return out;
        Matcher m = Pattern.compile("(\\d+)(?:\\.(\\d+))?(?:\\.(\\d+))?").matcher(v);
        if (!m.find()) return out;
        for (int i = 0; i < 3; i++) {
            String g = m.group(i + 1);
            try {
                out[i] = g == null ? 0 : Integer.parseInt(g);
            } catch (Throwable ignored) {}
        }
        return out;
    }

    static boolean isNewer(String remote, String current) {
        int[] a = parse(remote), b = parse(current);
        for (int i = 0; i < 3; i++) {
            if (a[i] != b[i]) return a[i] > b[i];
        }
        return false;
    }
}
