package com.martin.wrboost;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.security.MessageDigest;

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

    // Copia un asset verificando tamano y SHA-256; si algo falla no deja el archivo destino.
    static boolean copyVerified(InputStream in, File out, String expectedSha256) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            long total = 0;
            try (InputStream src = in; OutputStream os = new FileOutputStream(out)) {
                byte[] buf = new byte[8192];
                int r;
                while ((r = src.read(buf)) > 0) {
                    total += r;
                    if (!fitsSize(total)) {
                        out.delete();
                        return false;
                    }
                    md.update(buf, 0, r);
                    os.write(buf, 0, r);
                }
            }
            if (expectedSha256 == null || !expectedSha256.equalsIgnoreCase(hex(md.digest()))) {
                out.delete();
                return false;
            }
            return true;
        } catch (Throwable t) {
            try {
                out.delete();
            } catch (Throwable ignored) {}
            return false;
        }
    }

    static String hex(byte[] data) {
        StringBuilder sb = new StringBuilder();
        for (byte b : data) sb.append(String.format("%02x", b & 0xff));
        return sb.toString();
    }
}
