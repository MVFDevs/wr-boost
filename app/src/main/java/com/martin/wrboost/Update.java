package com.martin.wrboost;

final class Update {
    static final long MAX_BYTES = 50L * 1024 * 1024;

    private Update() {}

    static String assetName(String tag) {
        String t = tag == null ? "" : tag.trim();
        String v = (t.startsWith("v") || t.startsWith("V")) ? t.substring(1) : t;
        return "WRBoost-v" + v + ".apk";
    }

    static boolean fitsSize(long bytes) {
        return bytes >= 0 && bytes <= MAX_BYTES;
    }
}
