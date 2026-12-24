package com.martin.wrboost;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;
import android.os.IBinder;
import android.os.PowerManager;
import android.os.SystemClock;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

// Grabacion del monitor en segundo plano: sigue muestreando con el juego en primer plano
// y guarda cada fila a disco para no perder datos si el proceso muere.
public class MonitorService extends Service {
    static final String ACTION_START = "com.martin.wrboost.action.MON_START";
    static final String ACTION_STOP = "com.martin.wrboost.action.MON_STOP";
    private static final String CHANNEL = "wrboost_monitor";
    private static final int NOTIF_ID = 7;
    private static final String PENDING = "monitor_pending.csv";
    private static final String PREF_REC = "monitor_recording";
    private static final long PERIOD_MS = 9000;
    private static final long SCREEN_OFF_SLEEP_MS = 30000;

    static volatile boolean recording = false;
    static volatile Monitor.Muestra lastMuestra = null;
    static volatile int sampleCount = 0;
    static volatile String lastSavedPath = null;

    private final Object lock = new Object();
    private final Object stateLock = new Object();
    private final AtomicInteger runSeq = new AtomicInteger(0);
    private ExecutorService control;
    private Thread worker;
    private SharedPreferences prefs;
    private PowerManager power;

    static void start(Context c) {
        Intent i = new Intent(c, MonitorService.class).setAction(ACTION_START);
        if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(i);
        else c.startService(i);
    }

    static void stop(Context c) {
        if (!recording) return;
        c.startService(new Intent(c, MonitorService.class).setAction(ACTION_STOP));
    }

    @Override
    public void onCreate() {
        super.onCreate();
        prefs = getSharedPreferences(Cat.PREFS, MODE_PRIVATE);
        power = (PowerManager) getSystemService(Context.POWER_SERVICE);
        control = Executors.newSingleThreadExecutor();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        String action = intent != null ? intent.getAction() : null;
        if (ACTION_START.equals(action)) {
            synchronized (stateLock) {
                if (recording) return START_NOT_STICKY;
                crearCanal();
                try {
                    startForeground(NOTIF_ID, buildNotification());
                } catch (Throwable ignored) {}
                recording = true;
                sampleCount = 0;
                lastMuestra = null;
                lastSavedPath = null;
                prefs.edit().putBoolean(PREF_REC, true).apply();
                final int myRun = runSeq.incrementAndGet();
                control.execute(() -> beginSession(myRun));
            }
        } else if (ACTION_STOP.equals(action)) {
            synchronized (stateLock) {
                if (recording) {
                    recording = false;
                    final int stoppedRun = runSeq.incrementAndGet();
                    final int stopId = startId;
                    control.execute(() -> endSession(stoppedRun, stopId));
                }
            }
        }
        return START_NOT_STICKY;
    }

    @Override
    public void onTimeout(int startId, int fgsType) {
        synchronized (stateLock) {
            if (recording) {
                recording = false;
                final int stoppedRun = runSeq.incrementAndGet();
                control.execute(() -> endSession(stoppedRun, startId));
            } else {
                stopSelf(startId);
            }
        }
    }

    private void crearCanal() {
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
            if (nm == null) return;
            if (nm.getNotificationChannel(CHANNEL) == null) {
                NotificationChannel ch = new NotificationChannel(CHANNEL,
                        getString(R.string.mon_channel), NotificationManager.IMPORTANCE_LOW);
                ch.setShowBadge(false);
                nm.createNotificationChannel(ch);
            }
        }
    }

    private Notification buildNotification() {
        Intent open = new Intent(this, MainActivity.class);
        open.setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= 23) flags |= PendingIntent.FLAG_IMMUTABLE;
        PendingIntent pi = PendingIntent.getActivity(this, 0, open, flags);
        Notification.Builder b;
        if (Build.VERSION.SDK_INT >= 26) b = new Notification.Builder(this, CHANNEL);
        else b = new Notification.Builder(this);
        b.setSmallIcon(R.drawable.ic_stat)
                .setContentTitle(getString(R.string.mon_notif_title))
                .setContentText(getString(R.string.mon_notif_text))
                .setContentIntent(pi)
                .setOngoing(true);
        return b.build();
    }

    private void beginSession(final int myRun) {
        if (runSeq.get() != myRun) return;
        try {
            FileOutputStream fos = new FileOutputStream(new File(getFilesDir(), PENDING), false);
            fos.write((Monitor.CSV_HEADER + "\n").getBytes(StandardCharsets.UTF_8));
            fos.close();
        } catch (Throwable ignored) {}
        worker = new Thread(new Runnable() {
            @Override
            public void run() {
                while (recording && runSeq.get() == myRun) {
                    long t0 = SystemClock.elapsedRealtime();
                    if (power != null && !power.isInteractive()) {
                        try {
                            Thread.sleep(SCREEN_OFF_SLEEP_MS);
                        } catch (InterruptedException e) {
                            break;
                        }
                        continue;
                    }
                    Monitor.Muestra m = null;
                    try {
                        m = Monitor.muestrear(MonitorService.this, Juegos.WILD_RIFT);
                    } catch (Throwable ignored) {}
                    if (m != null && recording && runSeq.get() == myRun) {
                        boolean written;
                        synchronized (lock) {
                            written = recording && runSeq.get() == myRun && appendRow(m);
                        }
                        if (written) {
                            lastMuestra = m;
                            sampleCount++;
                        }
                    }
                    long sleep = Math.max(500, PERIOD_MS - (SystemClock.elapsedRealtime() - t0));
                    try {
                        Thread.sleep(sleep);
                    } catch (InterruptedException e) {
                        break;
                    }
                }
            }
        }, "wrboost-monitor");
        worker.start();
    }

    private boolean appendRow(Monitor.Muestra m) {
        try {
            FileOutputStream fos = new FileOutputStream(new File(getFilesDir(), PENDING), true);
            fos.write((Monitor.csv(m) + "\n").getBytes(StandardCharsets.UTF_8));
            fos.close();
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    // Corre en el hilo de control (fuera del hilo principal). stoppedRun ya fue invalidado al detener.
    private void endSession(int stoppedRun, int stopStartId) {
        Thread w = worker;
        worker = null;
        if (w != null) {
            w.interrupt();
            try {
                w.join(1500);
            } catch (InterruptedException ignored) {}
        }
        String path = null;
        File f = new File(getFilesDir(), PENDING);
        synchronized (lock) {
            try {
                if (f.exists()) {
                    byte[] data = readFile(f);
                    String csv = new String(data, StandardCharsets.UTF_8);
                    String[] lines = csv.split("\n");
                    if (lines.length > 1) {
                        String name = "wrboost_" + new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new Date()) + ".csv";
                        guardarUltimo(this, csv);
                        prefs.edit().putString("last_monitor_name", name).apply();
                        path = Monitor.publicar(this, csv, name);
                        if (path != null) {
                            try {
                                f.delete();
                            } catch (Throwable ignored) {}
                        }
                    } else {
                        try {
                            f.delete();
                        } catch (Throwable ignored) {}
                    }
                }
            } catch (Throwable ignored) {}
        }
        synchronized (stateLock) {
            boolean stale = runSeq.get() != stoppedRun;
            if (!recording) lastSavedPath = path;
            if (!stale && !recording) {
                prefs.edit().putBoolean(PREF_REC, false).apply();
                try {
                    stopForeground(true);
                } catch (Throwable ignored) {}
                stopSelfResult(stopStartId);
            }
        }
    }

    @Override
    public void onDestroy() {
        synchronized (stateLock) {
            recording = false;
            runSeq.incrementAndGet();
        }
        if (worker != null) worker.interrupt();
        if (control != null) control.shutdownNow();
        super.onDestroy();
    }

    private static byte[] readFile(File f) throws Exception {
        FileInputStream fis = new FileInputStream(f);
        try {
            byte[] buf = new byte[(int) f.length()];
            int off = 0, r;
            while (off < buf.length && (r = fis.read(buf, off, buf.length - off)) > 0) off += r;
            if (off == buf.length) return buf;
            byte[] out = new byte[off];
            System.arraycopy(buf, 0, out, 0, off);
            return out;
        } finally {
            fis.close();
        }
    }

    private static void guardarUltimo(Context c, String csv) {
        try {
            FileOutputStream fos = new FileOutputStream(new File(c.getFilesDir(), "last_monitor.csv"), false);
            fos.write(csv.getBytes(StandardCharsets.UTF_8));
            fos.close();
        } catch (Throwable ignored) {}
    }

    // Si el proceso murio grabando, publica el CSV pendiente en Descargas y devuelve [ruta, filas].
    static String[] recover(Context c) {
        if (recording) return null;
        SharedPreferences prefs = c.getSharedPreferences(Cat.PREFS, Context.MODE_PRIVATE);
        if (!prefs.getBoolean(PREF_REC, false)) return null;
        File f = new File(c.getFilesDir(), PENDING);
        String path = null;
        int rows = 0;
        try {
            if (f.exists()) {
                String csv = new String(readFile(f), StandardCharsets.UTF_8);
                String[] lines = csv.split("\n");
                rows = Math.max(0, lines.length - 1);
                if (rows > 0) {
                    String name = "wrboost_" + new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new Date()) + ".csv";
                    guardarUltimo(c, csv);
                    prefs.edit().putString("last_monitor_name", name).apply();
                    path = Monitor.publicar(c, csv, name);
                }
            }
        } catch (Throwable ignored) {}
        prefs.edit().putBoolean(PREF_REC, false).apply();
        try {
            f.delete();
        } catch (Throwable ignored) {}
        if (path == null) return null;
        return new String[]{path, String.valueOf(rows)};
    }
}
