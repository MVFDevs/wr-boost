package com.martin.wrboost;

import android.content.pm.PackageManager;

import java.io.BufferedReader;
import java.io.FileInputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

import moe.shizuku.server.IRemoteProcess;
import moe.shizuku.server.IShizukuService;
import rikka.shizuku.Shizuku;

final class Sh {
    private static final long DEFAULT_TIMEOUT_MS = 15000;

    static final class Result {
        final String out, err;
        final int code;

        Result(String out, int code, String err) {
            this.out = out;
            this.code = code;
            this.err = err == null ? "" : err;
        }

        boolean ok() {
            return code == 0;
        }
    }

    private Sh() {}

    static boolean binder() {
        try {
            return Shizuku.pingBinder();
        } catch (Throwable t) {
            return false;
        }
    }

    static boolean ready() {
        try {
            return Shizuku.pingBinder() && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED;
        } catch (Throwable t) {
            return false;
        }
    }

    static Result exec(String cmd) {
        return exec(cmd, DEFAULT_TIMEOUT_MS);
    }

    // Ejecuta sh -c con timeout, drena stdout/stderr y devuelve codigo de salida (-1 error, -2 timeout).
    static Result exec(String cmd, long timeoutMs) {
        if (!ready()) return new Result("", -1, "");
        IRemoteProcess p = null;
        try {
            IShizukuService service = IShizukuService.Stub.asInterface(Shizuku.getBinder());
            p = service.newProcess(new String[]{"sh", "-c", cmd}, null, null);
            final InputStream errIn = new FileInputStream(p.getErrorStream().getFileDescriptor());
            final StringBuilder errSb = new StringBuilder(); // max 4 KB para diagnostico
            Thread errThread = new Thread(() -> {
                byte[] buf = new byte[1024];
                try {
                    int r;
                    while ((r = errIn.read(buf)) >= 0) {
                        if (errSb.length() < 4096) errSb.append(new String(buf, 0, r, StandardCharsets.UTF_8));
                    }
                } catch (Throwable ignored) {
                } finally {
                    try {
                        errIn.close();
                    } catch (Throwable ignored) {}
                }
            }, "sh-err");
            errThread.setDaemon(true);
            errThread.start();

            final InputStream outIn = new FileInputStream(p.getInputStream().getFileDescriptor());
            final StringBuilder sb = new StringBuilder();
            Thread outThread = new Thread(() -> {
                try (BufferedReader br = new BufferedReader(new InputStreamReader(outIn, StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = br.readLine()) != null) sb.append(line).append('\n');
                } catch (Throwable ignored) {}
            }, "sh-out");
            outThread.setDaemon(true);
            outThread.start();

            int code = Integer.MIN_VALUE;
            long deadline = System.nanoTime() + timeoutMs * 1000000L;
            while (true) {
                try {
                    code = p.exitValue();
                    break;
                } catch (Throwable ignored) {}
                if (System.nanoTime() >= deadline) break;
                try {
                    Thread.sleep(120);
                } catch (InterruptedException e) {
                    break;
                }
            }
            if (code == Integer.MIN_VALUE) {
                try {
                    p.destroy();
                } catch (Throwable ignored) {}
                outThread.join(300);
                errThread.join(300);
                return new Result("", -2, errSb.toString());
            }
            outThread.join(1500);
            errThread.join(300);
            return new Result(sb.toString(), code, errSb.toString());
        } catch (Throwable t) {
            if (p != null) {
                try {
                    p.destroy();
                } catch (Throwable ignored) {}
            }
            return new Result("", -1, "");
        }
    }

    // Lectura: devuelve stdout, o null si Shizuku no esta disponible, fallo el arranque o hubo timeout.
    static String shell(String cmd) {
        Result r = exec(cmd);
        if (r.code == -1 || r.code == -2) return null;
        return r.out;
    }
}
