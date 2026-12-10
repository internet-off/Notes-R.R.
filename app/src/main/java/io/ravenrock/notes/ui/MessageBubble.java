package io.ravenrock.notes.ui;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.os.Handler;
import android.os.Looper;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

import android.text.TextUtils;

import io.ravenrock.notes.R;
import java.util.Locale;

import io.ravenrock.notes.model.Attachment;
import io.ravenrock.notes.store.AudioPlayerService;
import io.ravenrock.notes.store.AudioTrack;
import io.ravenrock.notes.model.Message;

public final class MessageBubble {
    public interface Callbacks {
        boolean isSelectionActive();
        void onToggleSelect(String messageId);
        void onContext(View v, int rawX, int rawY, String messageId);
        void onOpenAttachment(Attachment a);
        void onPlayAudio(Attachment a);
    }

    private MessageBubble() {
    }

    public static View build(Context ctx, AppHost host, final Message m,
            int order, final Callbacks cb) {
        FrameLayout wrap = new FrameLayout(ctx);
        LinearLayout bubble = new LinearLayout(ctx);
        bubble.setOrientation(LinearLayout.VERTICAL);
        int p = UiStyles.dp(ctx, 10);
        bubble.setPadding(p, p, p, UiStyles.dp(ctx, 8));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(order > 0 ? 0xFF12141A : 0xFF0A0B0D);
        bg.setStroke(Math.max(1, UiStyles.dp(ctx, 1)), order > 0 ? 0xFFFF7A1A : 0xFF222630);
        bg.setCornerRadius(UiStyles.dp(ctx, 14));
        bubble.setBackground(bg);

        ItemTouchTrigger.Listener cardTouch = new ItemTouchTrigger.Listener() {
            @Override
            public void onTap(View v) {
                if (cb.isSelectionActive()) {
                    cb.onToggleSelect(m.id);
                }
            }

            @Override
            public void onContext(View v, int rawX, int rawY) {
                cb.onContext(v, rawX, rawY, m.id);
            }
        };

        List<Attachment> imgs = new ArrayList<Attachment>();
        List<Attachment> docs = new ArrayList<Attachment>();
        for (int i = 0; i < m.attachments.size(); i++) {
            Attachment a = m.attachments.get(i);
            if (a != null && a.isImage()) {
                imgs.add(a);
            } else if (a != null) {
                docs.add(a);
            }
        }
        addImageGrid(ctx, host, bubble, m.id, imgs, cb);
        addDocs(ctx, bubble, m.id, docs, cb);

        if (m.text != null && !m.text.isEmpty()) {
            TextView body = new TextView(ctx);
            body.setText(LinkHighlighter.format(m.text));
            body.setTextColor(0xFFECEEF2);
            body.setTextSize(15f);
            LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            if (!imgs.isEmpty() || !docs.isEmpty()) {
                tp.topMargin = UiStyles.dp(ctx, 6);
            }
            bubble.addView(body, tp);
        }

        TextView time = new TextView(ctx);
        time.setText(TimeFormat.formatMessage(m.createdAt, m.updatedAt));
        time.setTextColor(0xFF8F96A3);
        time.setTextSize(11f);
        LinearLayout.LayoutParams mp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        mp.gravity = Gravity.END;
        mp.topMargin = UiStyles.dp(ctx, 4);
        bubble.addView(time, mp);

        ItemTouchTrigger.bind(bubble, cardTouch);
        FrameLayout.LayoutParams bp = new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        bp.rightMargin = UiStyles.dp(ctx, 44);
        wrap.addView(bubble, bp);

        TextView badge = new TextView(ctx);
        int sz = UiStyles.dp(ctx, 22);
        UiStyles.styleOrderBadge(badge, ctx, order);
        FrameLayout.LayoutParams gp = new FrameLayout.LayoutParams(sz, sz);
        gp.gravity = Gravity.TOP | Gravity.END;
        gp.topMargin = UiStyles.dp(ctx, 6);
        gp.rightMargin = UiStyles.dp(ctx, 8);
        wrap.addView(badge, gp);
        return wrap;
    }

    private static void addImageGrid(Context ctx, AppHost host, LinearLayout parent,
            final String msgId, List<Attachment> imgs, final Callbacks cb) {
        if (imgs.isEmpty()) {
            return;
        }
        int gap = UiStyles.dp(ctx, 4);
        if (imgs.size() == 1) {
            final Attachment a = imgs.get(0);
            ImageView iv = new ImageView(ctx);
            Bitmap bmp = host.images().getThumb(a.id, host.files().fileFor(a.id));
            if (bmp != null) {
                iv.setImageBitmap(bmp);
            } else {
                iv.setBackgroundColor(0xFF12141A);
            }
            iv.setAdjustViewBounds(true);
            iv.setMaxHeight(UiStyles.dp(ctx, 320));
            iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
            ItemTouchTrigger.bind(iv, new ItemTouchTrigger.Listener() {
                @Override
                public void onTap(View v) {
                    if (cb.isSelectionActive()) {
                        cb.onToggleSelect(msgId);
                    } else {
                        cb.onOpenAttachment(a);
                    }
                }

                @Override
                public void onContext(View v, int rawX, int rawY) {
                    cb.onContext(v, rawX, rawY, msgId);
                }
            });
            parent.addView(iv, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            return;
        }
        int h = UiStyles.dp(ctx, 136);
        for (int i = 0; i < imgs.size(); i += 2) {
            LinearLayout row = new LinearLayout(ctx);
            row.setOrientation(LinearLayout.HORIZONTAL);
            LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            if (i > 0) {
                rp.topMargin = gap;
            }
            for (int col = 0; col < 2 && i + col < imgs.size(); col++) {
                final Attachment a = imgs.get(i + col);
                ImageView iv = new ImageView(ctx);
                Bitmap bmp = host.images().getThumb(a.id, host.files().fileFor(a.id));
                if (bmp != null) {
                    iv.setImageBitmap(bmp);
                } else {
                    iv.setBackgroundColor(0xFF12141A);
                }
                iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
                ItemTouchTrigger.bind(iv, new ItemTouchTrigger.Listener() {
                    @Override
                    public void onTap(View v) {
                        if (cb.isSelectionActive()) {
                            cb.onToggleSelect(msgId);
                        } else {
                            cb.onOpenAttachment(a);
                        }
                    }

                    @Override
                    public void onContext(View v, int rawX, int rawY) {
                        cb.onContext(v, rawX, rawY, msgId);
                    }
                });
                LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(0, h, 1f);
                if (col == 1) {
                    ip.leftMargin = gap;
                }
                row.addView(iv, ip);
            }
            parent.addView(row, rp);
        }
    }

    private static void addDocs(Context ctx, LinearLayout parent,
            final String msgId, List<Attachment> docs, final Callbacks cb) {
        AudioTrack active = AudioPlayerService.getCurrentTrack();
        String activeId = active != null ? active.attachment.id : null;
        for (int i = 0; i < docs.size(); i++) {
            final Attachment a = docs.get(i);
            if (a.isAudio()) {
                boolean isCurrent = a.id.equals(activeId);
                boolean playingThis = isCurrent && AudioPlayerService.isPlaying();
                LinearLayout box = new LinearLayout(ctx);
                box.setOrientation(LinearLayout.VERTICAL);

                LinearLayout audioRow = new LinearLayout(ctx);
                audioRow.setOrientation(LinearLayout.HORIZONTAL);
                audioRow.setGravity(Gravity.CENTER_VERTICAL);
                audioRow.setMinimumHeight(UiStyles.dp(ctx, 44));

                ImageView playBtn = new ImageView(ctx);
                playBtn.setImageResource(playingThis ? R.drawable.ic_pause : R.drawable.ic_play);
                playBtn.setScaleType(ImageView.ScaleType.CENTER);
                int bsz = UiStyles.dp(ctx, 40);
                playBtn.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        Motion.spring(v);
                        if (cb.isSelectionActive()) cb.onToggleSelect(msgId);
                        else cb.onPlayAudio(a);
                    }
                });
                audioRow.addView(playBtn, new LinearLayout.LayoutParams(bsz, bsz));

                TextView title = new TextView(ctx);
                title.setText(a.name);
                title.setTextColor(isCurrent ? 0xFFFF7A1A : 0xFFECEEF2);
                title.setTextSize(14f);
                title.setSingleLine(true);
                title.setEllipsize(TextUtils.TruncateAt.MIDDLE);
                audioRow.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                box.addView(audioRow);

                if (isCurrent) addInlineScrubber(ctx, box, a.id);

                ItemTouchTrigger.bind(box, new ItemTouchTrigger.Listener() {
                    @Override
                    public void onTap(View v) {
                        if (cb.isSelectionActive()) cb.onToggleSelect(msgId);
                        else cb.onPlayAudio(a);
                    }
                    @Override
                    public void onContext(View v, int rawX, int rawY) {
                        cb.onContext(v, rawX, rawY, msgId);
                    }
                });
                parent.addView(box);
                continue;
            }
            parent.addView(buildFileTile(ctx, msgId, a, cb, i > 0));
        }
    }

    private static View buildFileTile(Context ctx, final String msgId, final Attachment a,
            final Callbacks cb, boolean topGap) {
        LinearLayout card = new LinearLayout(ctx);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        int pad = UiStyles.dp(ctx, 8);
        card.setPadding(pad, pad, UiStyles.dp(ctx, 10), pad);

        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xFF12141A);
        bg.setStroke(UiStyles.dp(ctx, 1), 0xFF222630);
        bg.setCornerRadius(UiStyles.dp(ctx, 12));
        card.setBackground(bg);

        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        if (topGap) cp.topMargin = UiStyles.dp(ctx, 6);
        card.setLayoutParams(cp);

        String ext = fileExt(a.name);
        TextView badge = new TextView(ctx);
        badge.setText(ext);
        badge.setTextColor(0xFFFFFFFF);
        badge.setTextSize(11f);
        badge.setGravity(Gravity.CENTER);
        badge.setSingleLine(true);
        GradientDrawable badgeBg = new GradientDrawable();
        badgeBg.setColor(extColor(ext));
        badgeBg.setCornerRadius(UiStyles.dp(ctx, 9));
        badge.setBackground(badgeBg);
        int bsz = UiStyles.dp(ctx, 40);
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(bsz, bsz);
        bp.rightMargin = UiStyles.dp(ctx, 10);
        card.addView(badge, bp);

        LinearLayout info = new LinearLayout(ctx);
        info.setOrientation(LinearLayout.VERTICAL);

        TextView name = new TextView(ctx);
        name.setText(a.name);
        name.setTextColor(0xFFECEEF2);
        name.setTextSize(14f);
        name.setSingleLine(true);
        name.setEllipsize(TextUtils.TruncateAt.MIDDLE);
        info.addView(name);

        TextView meta = new TextView(ctx);
        meta.setText(fmtSize(a.size) + (ext.isEmpty() ? "" : " · " + ext));
        meta.setTextColor(0xFF8F96A3);
        meta.setTextSize(11f);
        info.addView(meta);

        card.addView(info, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        ItemTouchTrigger.bind(card, new ItemTouchTrigger.Listener() {
            @Override
            public void onTap(View v) {
                if (cb.isSelectionActive()) cb.onToggleSelect(msgId);
                else cb.onOpenAttachment(a);
            }
            @Override
            public void onContext(View v, int rawX, int rawY) {
                cb.onContext(v, rawX, rawY, msgId);
            }
        });
        return card;
    }

    private static void addInlineScrubber(Context ctx, final LinearLayout container, final String trackId) {
        LinearLayout row = new LinearLayout(ctx);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(UiStyles.dp(ctx, 6), 0, UiStyles.dp(ctx, 4), UiStyles.dp(ctx, 4));
        final SeekBar sb = new SeekBar(ctx);
        sb.setMax(1000);
        final TextView timer = new TextView(ctx);
        timer.setTextColor(0xFF8F96A3);
        timer.setTextSize(11f);
        timer.setPadding(UiStyles.dp(ctx, 6), 0, 0, 0);
        final boolean[] seeking = new boolean[]{false};
        sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar bar, int progress, boolean fromUser) {
                if (fromUser) {
                    int dur = AudioPlayerService.getDurationMs();
                    if (dur > 0) timer.setText(fmtTime((int) ((long) dur * progress / 1000L)) + " / " + fmtTime(dur));
                }
            }
            @Override
            public void onStartTrackingTouch(SeekBar bar) { seeking[0] = true; }
            @Override
            public void onStopTrackingTouch(SeekBar bar) {
                seeking[0] = false;
                int dur = AudioPlayerService.getDurationMs();
                if (dur > 0) AudioPlayerService.seekTo((int) ((long) dur * bar.getProgress() / 1000L));
            }
        });
        row.addView(sb, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(timer);
        container.addView(row);
        final Handler h = new Handler(Looper.getMainLooper());
        h.post(new Runnable() {
            @Override
            public void run() {
                if (!container.isAttachedToWindow()) return;
                AudioTrack cur = AudioPlayerService.getCurrentTrack();
                if (cur == null || !cur.attachment.id.equals(trackId)) return;
                int dur = AudioPlayerService.getDurationMs(), pos = AudioPlayerService.getPositionMs();
                if (dur > 0) {
                    if (!seeking[0]) sb.setProgress((int) ((long) pos * 1000L / dur));
                    timer.setText(fmtTime(pos) + " / " + fmtTime(dur));
                }
                h.postDelayed(this, 400);
            }
        });
    }

    private static String fileExt(String name) {
        if (name == null) return "FILE";
        int dot = name.lastIndexOf('.');
        if (dot < 0 || dot == name.length() - 1) return "FILE";
        String ext = name.substring(dot + 1).toUpperCase(Locale.US);
        return ext.length() > 4 ? ext.substring(0, 4) : ext;
    }

    private static int extColor(String ext) {
        if ("PDF".equals(ext)) return 0xFFD94A38;
        if ("ZIP".equals(ext) || "RAR".equals(ext) || "7Z".equals(ext)) return 0xFFB87A1E;
        if ("APK".equals(ext)) return 0xFF2E8B57;
        if ("TXT".equals(ext) || "MD".equals(ext) || "DOC".equals(ext) || "DOCX".equals(ext)) return 0xFF2B6CB0;
        return 0xFF3A4150;
    }

    private static String fmtSize(long bytes) {
        if (bytes < 1024) return bytes + " Б";
        if (bytes < 1024 * 1024) return String.format(Locale.US, "%.1f КБ", bytes / 1024.0);
        return String.format(Locale.US, "%.1f МБ", bytes / (1024.0 * 1024.0));
    }

    private static String fmtTime(int ms) {
        int sec = Math.max(0, ms / 1000);
        return String.format(Locale.US, "%d:%02d", sec / 60, sec % 60);
    }
}
