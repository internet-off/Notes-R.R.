package io.ravenrock.notes.store;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.provider.DocumentsContract;
import android.provider.OpenableColumns;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Locale;

import io.ravenrock.notes.MainActivity;
import io.ravenrock.notes.R;

public class TransferService extends Service {
    public static final String CHANNEL_ID = "notes_transfer";
    public static final int NOTIF_ID = 902;
    public static final String ACT_PAUSE = "io.ravenrock.notes.TRANSFER_PAUSE";
    public static final String ACT_CANCEL = "io.ravenrock.notes.TRANSFER_CANCEL";

    public interface ExportTask {
        void run(OutputStream out) throws Exception;
    }

    public interface ImportTask {
        void run(InputStream in) throws Exception;
    }

    public interface Callback {
        void onDone(boolean isImport);
        void onError(String msg);
    }

    private static volatile boolean running;
    private static volatile boolean paused;
    private static volatile boolean cancelled;
    private static volatile String taskTitle = "";
    private static volatile boolean taskIsImport;
    private static volatile Uri taskUri;
    private static volatile ExportTask exportTask;
    private static volatile ImportTask importTask;
    private static volatile Callback callback;
    private static volatile TransferService instance;

    public static boolean isBusy() {
        return running;
    }

    public static void startExport(Context ctx, String title, Uri uri, ExportTask task, Callback cb) {
        if (running || uri == null || task == null) return;
        taskTitle = title;
        taskIsImport = false;
        taskUri = uri;
        exportTask = task;
        importTask = null;
        callback = cb;
        paused = false;
        cancelled = false;
        running = true;
        launch(ctx, "START");
    }

    public static void startImport(Context ctx, String title, Uri uri, ImportTask task, Callback cb) {
        if (running || uri == null || task == null) return;
        taskTitle = title;
        taskIsImport = true;
        taskUri = uri;
        importTask = task;
        exportTask = null;
        callback = cb;
        paused = false;
        cancelled = false;
        running = true;
        launch(ctx, "START");
    }

    private static void launch(Context ctx, String action) {
        Intent i = new Intent(ctx, TransferService.class);
        i.setAction(action);
        if (Build.VERSION.SDK_INT >= 26) ctx.startForegroundService(i);
        else ctx.startService(i);
    }

    private long doneBytes;
    private long totalBytes;
    private final Object lock = new Object();
    private volatile Thread workerThread;
    private long lastNotifyMs;

    @Override
    public IBinder onBind(Intent intent) { return null; }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        instance = this;
        ensureChannel();
        String act = intent != null ? intent.getAction() : null;
        if (ACT_PAUSE.equals(act)) {
            synchronized (lock) {
                paused = !paused;
                lock.notifyAll();
            }
            int pct = totalBytes > 0 ? (int) Math.min(100L, doneBytes * 100L / totalBytes) : 0;
            String sub = paused ? "На паузе · " + fmtMb(doneBytes)
                : (totalBytes > 0 ? pct + "% (" + fmtMb(doneBytes) + " / " + fmtMb(totalBytes) + ")" : fmtMb(doneBytes));
            startForeground(NOTIF_ID, buildNotif(pct, totalBytes <= 0, sub));
            return START_NOT_STICKY;
        }
        if (ACT_CANCEL.equals(act)) {
            synchronized (lock) {
                cancelled = true;
                paused = false;
                lock.notifyAll();
            }
            Thread wt = workerThread;
            if (wt != null) wt.interrupt();
            startForeground(NOTIF_ID, buildNotif(0, true, "Отмена..."));
            return START_NOT_STICKY;
        }
        startForeground(NOTIF_ID, buildNotif(0, true, "Подготовка..."));
        Thread t = new Thread(new Runnable() {
            @Override
            public void run() { runWorker(); }
        });
        workerThread = t;
        t.start();
        return START_NOT_STICKY;
    }

    private void runWorker() {
        final Handler main = new Handler(Looper.getMainLooper());
        final Callback cb = callback;
        final Uri uri = taskUri;
        final boolean isImp = taskIsImport;
        doneBytes = 0L;
        totalBytes = isImp ? queryUriSize(uri) : 0L;
        TransferStreams.Control ctrl = new TransferStreams.Control() {
            @Override
            public void awaitIfPaused() throws IOException {
                if (cancelled) throw new IOException("CANCELLED");
                synchronized (lock) {
                    while (paused && !cancelled) {
                        try { lock.wait(200); } catch (InterruptedException ie) {
                            if (cancelled) throw new IOException("CANCELLED");
                        }
                    }
                    if (cancelled) throw new IOException("CANCELLED");
                }
            }
            @Override
            public void onBytes(long delta) {
                doneBytes += delta;
                if (paused || cancelled) return;
                long now = System.currentTimeMillis();
                if (now - lastNotifyMs >= 450L) {
                    lastNotifyMs = now;
                    pushNotification(false);
                }
            }
        };
        try {
            if (isImp) {
                InputStream raw = getContentResolver().openInputStream(uri);
                if (raw == null) throw new IOException("Не удалось открыть файл");
                TransferStreams.ControlledInput cin = new TransferStreams.ControlledInput(raw, ctrl);
                try { importTask.run(cin); } finally { cin.close(); }
            } else {
                OutputStream raw = getContentResolver().openOutputStream(uri);
                if (raw == null) throw new IOException("Не удалось создать файл");
                TransferStreams.ControlledOutput cout = new TransferStreams.ControlledOutput(raw, ctrl);
                try { exportTask.run(cout); } finally { cout.close(); }
            }
            finishClean(main, cb, isImp, null);
        } catch (final Exception e) {
            if (!isImp && uri != null) {
                try { DocumentsContract.deleteDocument(getContentResolver(), uri); } catch (Exception ignored) {}
            }
            String err = cancelled ? null : (e.getMessage() != null ? e.getMessage() : "Ошибка передачи");
            finishClean(main, cb, isImp, err);
        }
    }

    private void finishClean(Handler main, final Callback cb, final boolean isImp, final String err) {
        running = false;
        paused = false;
        exportTask = null;
        importTask = null;
        stopForeground(true);
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (nm != null) nm.cancel(NOTIF_ID);
        stopSelf();
        main.post(new Runnable() {
            @Override
            public void run() {
                if (cb == null) return;
                if (err != null) cb.onError(err);
                else if (!cancelled) cb.onDone(isImp);
            }
        });
    }

    private void pushNotification(boolean indet) {
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (nm == null) return;
        int pct = totalBytes > 0 ? (int) Math.min(100L, doneBytes * 100L / totalBytes) : 0;
        String sub = paused ? "На паузе · " + fmtMb(doneBytes)
            : (totalBytes > 0 ? pct + "% (" + fmtMb(doneBytes) + " / " + fmtMb(totalBytes) + ")" : fmtMb(doneBytes));
        nm.notify(NOTIF_ID, buildNotif(pct, indet || totalBytes <= 0, sub));
    }

    private Notification buildNotif(int pct, boolean indet, String text) {
        int fl = PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0);
        PendingIntent openPi = PendingIntent.getActivity(this, 10, new Intent(this, MainActivity.class), fl);
        Intent pInt = new Intent(this, TransferService.class);
        pInt.setAction(ACT_PAUSE);
        PendingIntent pausePi = PendingIntent.getService(this, 11, pInt, fl);
        Intent cInt = new Intent(this, TransferService.class);
        cInt.setAction(ACT_CANCEL);
        PendingIntent cancelPi = PendingIntent.getService(this, 12, cInt, fl);
        Notification.Builder b = Build.VERSION.SDK_INT >= 26
            ? new Notification.Builder(this, CHANNEL_ID) : new Notification.Builder(this);
        b.setSmallIcon(R.drawable.ic_music)
            .setContentTitle(taskTitle)
            .setContentText(text)
            .setContentIntent(openPi)
            .setOnlyAlertOnce(true)
            .setOngoing(true)
            .setProgress(100, pct, indet)
            .addAction(0, paused ? "Продолжить" : "Пауза", pausePi)
            .addAction(0, "Отмена", cancelPi);
        return b.build();
    }

    private long queryUriSize(Uri uri) {
        Cursor c = null;
        try {
            c = getContentResolver().query(uri, new String[]{OpenableColumns.SIZE}, null, null, null);
            if (c != null && c.moveToFirst() && !c.isNull(0)) return c.getLong(0);
        } catch (Exception ignored) {
        } finally {
            if (c != null) c.close();
        }
        return 0L;
    }

    private static String fmtMb(long b) {
        return String.format(Locale.US, "%.1f МБ", b / (1024.0 * 1024.0));
    }

    private void ensureChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
            if (nm != null) {
                NotificationChannel ch = new NotificationChannel(CHANNEL_ID, "Передача архивов", NotificationManager.IMPORTANCE_LOW);
                ch.setShowBadge(false);
                nm.createNotificationChannel(ch);
            }
        }
    }
}
