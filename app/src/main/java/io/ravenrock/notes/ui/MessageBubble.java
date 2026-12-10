package io.ravenrock.notes.ui;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

import android.text.TextUtils;

import io.ravenrock.notes.R;
import io.ravenrock.notes.model.Attachment;
import io.ravenrock.notes.store.AudioPlayerService;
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
        for (int i = 0; i < docs.size(); i++) {
            final Attachment a = docs.get(i);
            if (a.isAudio()) {
                LinearLayout audioRow = new LinearLayout(ctx);
                audioRow.setOrientation(LinearLayout.HORIZONTAL);
                audioRow.setGravity(Gravity.CENTER_VERTICAL);
                audioRow.setMinimumHeight(UiStyles.dp(ctx, 44));

                ImageView playBtn = new ImageView(ctx);
                boolean playingThis = AudioPlayerService.isPlayingAttachment(a.id);
                playBtn.setImageResource(playingThis ? R.drawable.ic_pause : R.drawable.ic_play);
                playBtn.setScaleType(ImageView.ScaleType.CENTER);
                int bsz = UiStyles.dp(ctx, 40);
                playBtn.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        Motion.spring(v);
                        if (cb.isSelectionActive()) {
                            cb.onToggleSelect(msgId);
                        } else {
                            cb.onPlayAudio(a);
                        }
                    }
                });
                audioRow.addView(playBtn, new LinearLayout.LayoutParams(bsz, bsz));

                TextView title = new TextView(ctx);
                title.setText(a.name);
                title.setTextColor(playingThis ? 0xFFFF7A1A : 0xFFECEEF2);
                title.setTextSize(14f);
                title.setSingleLine(true);
                title.setEllipsize(TextUtils.TruncateAt.MIDDLE);
                audioRow.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

                ItemTouchTrigger.bind(audioRow, new ItemTouchTrigger.Listener() {
                    @Override
                    public void onTap(View v) {
                        if (cb.isSelectionActive()) {
                            cb.onToggleSelect(msgId);
                        } else {
                            cb.onPlayAudio(a);
                        }
                    }

                    @Override
                    public void onContext(View v, int rawX, int rawY) {
                        cb.onContext(v, rawX, rawY, msgId);
                    }
                });
                parent.addView(audioRow);
                continue;
            }
            TextView row = UiStyles.makeActionText(ctx, a.name, 0xFFFF7A1A);
            row.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
            row.setPadding(0, 0, 0, 0);
            ItemTouchTrigger.bind(row, new ItemTouchTrigger.Listener() {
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
            parent.addView(row);
        }
    }
}
