package io.ravenrock.notes.store;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.os.Build;
import android.os.IBinder;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

import io.ravenrock.notes.MainActivity;
import io.ravenrock.notes.R;

public class AudioPlayerService extends Service {
    public static final String ACT_TOGGLE = "io.ravenrock.notes.AUDIO_TOGGLE";
    public static final String ACT_PREV = "io.ravenrock.notes.AUDIO_PREV";
    public static final String ACT_NEXT = "io.ravenrock.notes.AUDIO_NEXT";
    public static final String ACT_STOP = "io.ravenrock.notes.AUDIO_STOP";
    private static final String CHANNEL_ID = "notes_audio_player";
    private static final int NOTIF_ID = 701;

    public interface Listener {
        void onAudioStateChanged();
    }

    private static AudioPlayerService instance;
    private static final List<Listener> listeners = new ArrayList<Listener>();
    private static final List<AudioTrack> queue = new ArrayList<AudioTrack>();
    private static int currentIndex = -1;
    private static boolean playing = false;
    private static AttachmentStore fileStore;
    private static NoteStore noteStore;
    private static String anchorBranchId;

    private MediaPlayer player;

    public static void addListener(Listener l) {
        if (l != null && !listeners.contains(l)) {
            listeners.add(l);
        }
    }

    public static void removeListener(Listener l) {
        listeners.remove(l);
    }

    public static List<AudioTrack> getQueue() {
        return queue;
    }

    public static int getCurrentIndex() {
        return currentIndex;
    }

    public static AudioTrack getCurrentTrack() {
        if (currentIndex >= 0 && currentIndex < queue.size()) {
            return queue.get(currentIndex);
        }
        return null;
    }

    public static boolean isPlaying() {
        return playing;
    }

    public static boolean isPlayingAttachment(String attachmentId) {
        AudioTrack t = getCurrentTrack();
        return playing && t != null && t.attachment.id.equals(attachmentId);
    }

    public static int getPositionMs() {
        if (instance != null && instance.player != null) {
            try {
                return instance.player.getCurrentPosition();
            } catch (Exception ignored) {
            }
        }
        return 0;
    }

    public static int getDurationMs() {
        if (instance != null && instance.player != null) {
            try {
                return instance.player.getDuration();
            } catch (Exception ignored) {
            }
        }
        return 0;
    }

    public static void seekTo(int ms) {
        if (instance != null && instance.player != null) {
            try {
                instance.player.seekTo(ms);
            } catch (Exception ignored) {
            }
        }
    }

    public static void bindStores(NoteStore store, AttachmentStore files) {
        noteStore = store;
        fileStore = files;
    }

    public static void startQueue(Context ctx, NoteStore store, AttachmentStore files,
            String branchId, List<AudioTrack> tracks, int startIdx) {
        if (tracks == null || tracks.isEmpty()) {
            return;
        }
        noteStore = store;
        fileStore = files;
        anchorBranchId = branchId;
        queue.clear();
        queue.addAll(tracks);
        currentIndex = Math.max(0, Math.min(startIdx, queue.size() - 1));
        sendCmd(ctx, "PLAY_INDEX");
    }

    public static void refreshQueue(Context ctx) {
        if (noteStore == null) {
            return;
        }
        if (fileStore == null) {
            fileStore = new AttachmentStore(ctx.getFilesDir());
        }
        AudioTrack cur = getCurrentTrack();
        String curId = cur == null ? null : cur.attachment.id;
        boolean wasPlaying = playing;
        String startBr = anchorBranchId;
        if (startBr == null || !hasBranch(startBr)) {
            startBr = noteStore.branches.isEmpty() ? null : noteStore.branches.get(0).id;
            anchorBranchId = startBr;
        }
        if (startBr == null) {
            queue.clear();
            currentIndex = -1;
            if (instance != null || wasPlaying) {
                sendCmd(ctx, ACT_STOP);
            }
            notifyListeners();
            return;
        }
        AudioQueue.Built built = AudioQueue.buildFromBranch(noteStore, fileStore, startBr, curId);
        queue.clear();
        queue.addAll(built.tracks);
        if (queue.isEmpty()) {
            currentIndex = -1;
            if (instance != null || wasPlaying) {
                sendCmd(ctx, ACT_STOP);
            }
            notifyListeners();
            return;
        }
        currentIndex = curId != null ? built.startIndex : Math.max(0, Math.min(currentIndex, queue.size() - 1));
        AudioTrack next = getCurrentTrack();
        boolean trackChanged = curId != null && (next == null || !curId.equals(next.attachment.id));
        if (trackChanged) {
            if (wasPlaying) {
                sendCmd(ctx, "PLAY_INDEX");
            } else if (instance != null) {
                instance.updateNotification();
            }
        } else if (instance != null) {
            instance.updateNotification();
        }
        notifyListeners();
    }

    private static boolean hasBranch(String branchId) {
        for (int i = 0; i < noteStore.branches.size(); i++) {
            if (noteStore.branches.get(i).id.equals(branchId)) {
                return true;
            }
        }
        return false;
    }

    public static boolean isCurrentAttachment(String attachmentId) {
        AudioTrack t = getCurrentTrack();
        return t != null && t.attachment.id.equals(attachmentId);
    }

    public static void playAt(Context ctx, int index) {
        if (index < 0 || index >= queue.size()) {
            return;
        }
        currentIndex = index;
        sendCmd(ctx, "PLAY_INDEX");
    }

    public static void toggle(Context ctx) {
        sendCmd(ctx, ACT_TOGGLE);
    }

    public static void step(Context ctx, int delta) {
        sendCmd(ctx, delta < 0 ? ACT_PREV : ACT_NEXT);
    }

    private static void sendCmd(Context ctx, String action) {
        Intent i = new Intent(ctx, AudioPlayerService.class);
        i.setAction(action);
        if (Build.VERSION.SDK_INT >= 26) {
            ctx.startForegroundService(i);
        } else {
            ctx.startService(i);
        }
    }

    @Override
    public void onCreate() {
        super.onCreate();
        instance = this;
        ensureChannel();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        String act = intent == null ? null : intent.getAction();
        if ("PLAY_INDEX".equals(act)) {
            playCurrent();
        } else if (ACT_TOGGLE.equals(act)) {
            toggleInternal();
        } else if (ACT_PREV.equals(act)) {
            stepInternal(-1);
        } else if (ACT_NEXT.equals(act)) {
            stepInternal(1);
        } else if (ACT_STOP.equals(act)) {
            stopPlayer();
            stopForeground(true);
            stopSelf();
        }
        return START_NOT_STICKY;
    }
    private void playCurrent() {
        AudioTrack track = getCurrentTrack();
        if (track == null) {
            return;
        }
        if (fileStore == null) {
            fileStore = new AttachmentStore(getFilesDir());
        }
        File f = fileStore.fileFor(track.attachment.id);
        if (!f.exists()) {
            stepInternal(1);
            return;
        }
        stopPlayer();
        try {
            player = new MediaPlayer();
            player.setAudioStreamType(AudioManager.STREAM_MUSIC);
            player.setDataSource(f.getAbsolutePath());
            player.setOnCompletionListener(new MediaPlayer.OnCompletionListener() {
                @Override
                public void onCompletion(MediaPlayer mp) {
                    stepInternal(1);
                }
            });
            player.prepare();
            player.start();
            playing = true;
            updateNotification();
            notifyListeners();
        } catch (Exception e) {
            playing = false;
            notifyListeners();
        }
    }

    private void toggleInternal() {
        if (player == null) {
            playCurrent();
            return;
        }
        try {
            if (player.isPlaying()) {
                player.pause();
                playing = false;
            } else {
                player.start();
                playing = true;
            }
            updateNotification();
            notifyListeners();
        } catch (Exception ignored) {
        }
    }

    private void stepInternal(int delta) {
        if (queue.isEmpty()) {
            return;
        }
        currentIndex = (currentIndex + delta + queue.size()) % queue.size();
        playCurrent();
    }

    private void stopPlayer() {
        if (player != null) {
            try {
                player.stop();
            } catch (Exception ignored) {
            }
            try {
                player.release();
            } catch (Exception ignored) {
            }
            player = null;
        }
        playing = false;
    }

    private void ensureChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
            if (nm != null) {
                NotificationChannel ch = new NotificationChannel(
                    CHANNEL_ID, "Аудиоплеер", NotificationManager.IMPORTANCE_LOW);
                ch.setShowBadge(false);
                nm.createNotificationChannel(ch);
            }
        }
    }

    private void updateNotification() {
        AudioTrack t = getCurrentTrack();
        String title = t == null ? "Notes RavenRock" : t.attachment.name;
        String sub = t == null ? "" : t.sourceLabel;
        int flags = PendingIntent.FLAG_UPDATE_CURRENT
            | (Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0);

        Intent openIntent = new Intent(this, MainActivity.class);
        openIntent.setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP);
        PendingIntent contentPi = PendingIntent.getActivity(this, 0, openIntent, flags);

        PendingIntent prevPi = servicePi(ACT_PREV, 1, flags);
        PendingIntent togglePi = servicePi(ACT_TOGGLE, 2, flags);
        PendingIntent nextPi = servicePi(ACT_NEXT, 3, flags);

        Notification.Builder b = Build.VERSION.SDK_INT >= 26
            ? new Notification.Builder(this, CHANNEL_ID)
            : new Notification.Builder(this);
        b.setSmallIcon(R.drawable.ic_music)
            .setContentTitle(title)
            .setContentText(sub)
            .setContentIntent(contentPi)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setOngoing(playing)
            .addAction(new Notification.Action.Builder(R.drawable.ic_prev, "Пред", prevPi).build())
            .addAction(new Notification.Action.Builder(
                playing ? R.drawable.ic_pause : R.drawable.ic_play,
                playing ? "Пауза" : "Плей", togglePi).build())
            .addAction(new Notification.Action.Builder(R.drawable.ic_next, "След", nextPi).build());
        if (Build.VERSION.SDK_INT >= 21) {
            b.setStyle(new Notification.MediaStyle().setShowActionsInCompactView(0, 1, 2));
        }

        Notification notif = b.build();
        if (playing) {
            startForeground(NOTIF_ID, notif);
        } else {
            stopForeground(false);
            NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
            if (nm != null) {
                nm.notify(NOTIF_ID, notif);
            }
        }
    }

    private PendingIntent servicePi(String action, int reqCode, int flags) {
        Intent i = new Intent(this, AudioPlayerService.class);
        i.setAction(action);
        return PendingIntent.getService(this, reqCode, i, flags);
    }

    private static void notifyListeners() {
        for (int i = 0; i < listeners.size(); i++) {
            listeners.get(i).onAudioStateChanged();
        }
    }

    @Override
    public void onDestroy() {
        stopPlayer();
        instance = null;
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
