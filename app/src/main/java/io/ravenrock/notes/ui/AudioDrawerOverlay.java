package io.ravenrock.notes.ui;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.SeekBar;
import android.widget.TextView;

import java.util.List;
import java.util.Locale;

import io.ravenrock.notes.R;
import io.ravenrock.notes.store.AudioPlayerService;
import io.ravenrock.notes.store.AudioTrack;

public class AudioDrawerOverlay extends FrameLayout implements AudioPlayerService.Listener {
    public interface OnJumpListener {
        void onJump(AudioTrack track);
    }

    private final LinearLayout drawer;
    private final TextView nowTitle;
    private final TextView nowSub;
    private final TextView timeView;
    private final SeekBar seekBar;
    private final ImageView playBtn;
    private final BaseAdapter adapter;
    private final Handler ticker = new Handler(Looper.getMainLooper());
    private boolean userSeeking;
    private OnJumpListener jumpListener;

    private final Runnable tickTask = new Runnable() {
        @Override
        public void run() {
            if (isOpen()) {
                syncProgress();
                ticker.postDelayed(this, 500);
            }
        }
    };

    public AudioDrawerOverlay(final Context ctx) {
        super(ctx);
        setBackgroundColor(0xB3000000);
        setVisibility(GONE);
        setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                close();
            }
        });

        drawer = new LinearLayout(ctx);
        drawer.setOrientation(LinearLayout.VERTICAL);
        drawer.setBackgroundColor(0xFF0A0B0D);
        drawer.setClickable(true);

        LinearLayout playerBox = new LinearLayout(ctx);
        playerBox.setOrientation(LinearLayout.VERTICAL);
        playerBox.setBackgroundColor(0xFF12141A);
        int p = UiStyles.dp(ctx, 12);
        playerBox.setPadding(p, p, p, p);

        LinearLayout headRow = new LinearLayout(ctx);
        headRow.setOrientation(LinearLayout.HORIZONTAL);
        headRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout titleCol = new LinearLayout(ctx);
        titleCol.setOrientation(LinearLayout.VERTICAL);

        nowTitle = new TextView(ctx);
        nowTitle.setText("Очередь пуста");
        nowTitle.setTextColor(0xFFECEEF2);
        nowTitle.setTextSize(15f);
        nowTitle.setSingleLine(true);
        nowTitle.setEllipsize(TextUtils.TruncateAt.MIDDLE);
        titleCol.addView(nowTitle);

        nowSub = new TextView(ctx);
        nowSub.setTextColor(0xFF8F96A3);
        nowSub.setTextSize(12f);
        nowSub.setSingleLine(true);
        nowSub.setEllipsize(TextUtils.TruncateAt.END);
        titleCol.addView(nowSub);
        headRow.addView(titleCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        ImageView refreshBtn = makeCtrlBtn(ctx, R.drawable.ic_refresh, new OnClickListener() {
            @Override
            public void onClick(View v) {
                Motion.spring(v);
                AudioPlayerService.refreshQueue(ctx);
                onAudioStateChanged();
            }
        });
        int rsz = UiStyles.dp(ctx, 40);
        headRow.addView(refreshBtn, new LinearLayout.LayoutParams(rsz, rsz));
        playerBox.addView(headRow);

        seekBar = new SeekBar(ctx);
        seekBar.setMax(1000);
        seekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar sb, int progress, boolean fromUser) {
                if (fromUser) {
                    int dur = AudioPlayerService.getDurationMs();
                    if (dur > 0) {
                        int pos = (int) ((long) dur * progress / 1000L);
                        timeView.setText(fmtTime(pos) + " / " + fmtTime(dur));
                    }
                }
            }

            @Override
            public void onStartTrackingTouch(SeekBar sb) {
                userSeeking = true;
            }

            @Override
            public void onStopTrackingTouch(SeekBar sb) {
                userSeeking = false;
                int dur = AudioPlayerService.getDurationMs();
                if (dur > 0) {
                    AudioPlayerService.seekTo((int) ((long) dur * sb.getProgress() / 1000L));
                }
            }
        });
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sp.topMargin = UiStyles.dp(ctx, 8);
        playerBox.addView(seekBar, sp);

        LinearLayout ctrl = new LinearLayout(ctx);
        ctrl.setOrientation(LinearLayout.HORIZONTAL);
        ctrl.setGravity(Gravity.CENTER_VERTICAL);

        timeView = new TextView(ctx);
        timeView.setText("00:00 / 00:00");
        timeView.setTextColor(0xFF8F96A3);
        timeView.setTextSize(12f);
        ctrl.addView(timeView, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        int bsz = UiStyles.dp(ctx, 44);
        ImageView prevBtn = makeCtrlBtn(ctx, R.drawable.ic_prev, new OnClickListener() {
            @Override
            public void onClick(View v) {
                Motion.spring(v);
                AudioPlayerService.step(ctx, -1);
            }
        });
        ctrl.addView(prevBtn, new LinearLayout.LayoutParams(bsz, bsz));

        playBtn = makeCtrlBtn(ctx, R.drawable.ic_play, new OnClickListener() {
            @Override
            public void onClick(View v) {
                Motion.spring(v);
                AudioPlayerService.toggle(ctx);
            }
        });
        ctrl.addView(playBtn, new LinearLayout.LayoutParams(bsz, bsz));

        ImageView nextBtn = makeCtrlBtn(ctx, R.drawable.ic_next, new OnClickListener() {
            @Override
            public void onClick(View v) {
                Motion.spring(v);
                AudioPlayerService.step(ctx, 1);
            }
        });
        ctrl.addView(nextBtn, new LinearLayout.LayoutParams(bsz, bsz));
        playerBox.addView(ctrl);
        drawer.addView(playerBox);
        ListView queueList = new ListView(ctx);
        queueList.setDivider(null);
        queueList.setDividerHeight(0);
        adapter = new QueueAdapter();
        queueList.setAdapter(adapter);
        drawer.addView(queueList, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        int drawerW = Math.min(UiStyles.dp(ctx, 320),
            (int) (ctx.getResources().getDisplayMetrics().widthPixels * 0.84f));
        LayoutParams dp = new LayoutParams(drawerW, ViewGroup.LayoutParams.MATCH_PARENT);
        dp.gravity = Gravity.START;
        addView(drawer, dp);
    }

    private ImageView makeCtrlBtn(Context ctx, int resId, OnClickListener l) {
        ImageView iv = new ImageView(ctx);
        iv.setImageResource(resId);
        iv.setScaleType(ImageView.ScaleType.CENTER);
        iv.setOnClickListener(l);
        return iv;
    }

    public void setOnJumpListener(OnJumpListener l) {
        jumpListener = l;
    }

    public boolean isOpen() {
        return getVisibility() == VISIBLE;
    }

    public void open() {
        setVisibility(VISIBLE);
        AudioPlayerService.addListener(this);
        onAudioStateChanged();
        ticker.removeCallbacks(tickTask);
        ticker.post(tickTask);
    }

    public void close() {
        setVisibility(GONE);
        ticker.removeCallbacks(tickTask);
        AudioPlayerService.removeListener(this);
    }

    @Override
    public void onAudioStateChanged() {
        AudioTrack cur = AudioPlayerService.getCurrentTrack();
        if (cur != null) {
            nowTitle.setText(cur.attachment.name);
            nowSub.setText(cur.sourceLabel);
        } else {
            nowTitle.setText("Очередь пуста");
            nowSub.setText("Нажми Play на любом аудио в чате или поиске");
        }
        playBtn.setImageResource(AudioPlayerService.isPlaying() ? R.drawable.ic_pause : R.drawable.ic_play);
        syncProgress();
        adapter.notifyDataSetChanged();
    }

    private void syncProgress() {
        int dur = AudioPlayerService.getDurationMs();
        int pos = AudioPlayerService.getPositionMs();
        timeView.setText(fmtTime(pos) + " / " + fmtTime(dur));
        if (!userSeeking) {
            seekBar.setProgress(dur > 0 ? (int) ((long) pos * 1000L / dur) : 0);
        }
    }

    private static String fmtTime(int ms) {
        int totalSec = Math.max(0, ms / 1000);
        int min = totalSec / 60;
        int sec = totalSec % 60;
        return String.format(Locale.US, "%02d:%02d", min, sec);
    }

    private float downX;

    @Override
    public boolean onInterceptTouchEvent(MotionEvent ev) {
        int slop = ViewConfiguration.get(getContext()).getScaledTouchSlop() * 2;
        if (ev.getActionMasked() == MotionEvent.ACTION_DOWN) {
            downX = ev.getX();
        } else if (ev.getActionMasked() == MotionEvent.ACTION_MOVE) {
            if (downX - ev.getX() > slop) {
                close();
                return true;
            }
        }
        return false;
    }

    private class QueueAdapter extends BaseAdapter {
        @Override
        public int getCount() {
            return AudioPlayerService.getQueue().size();
        }

        @Override
        public Object getItem(int position) {
            return AudioPlayerService.getQueue().get(position);
        }

        @Override
        public long getItemId(int position) {
            return position;
        }

        @Override
        public View getView(final int position, View convertView, ViewGroup parent) {
            Context ctx = getContext();
            List<AudioTrack> q = AudioPlayerService.getQueue();
            final AudioTrack t = q.get(position);
            boolean active = position == AudioPlayerService.getCurrentIndex();

            LinearLayout row = new LinearLayout(ctx);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setBackgroundColor(active ? 0xFF12141A : 0xFF0A0B0D);
            row.setMinimumHeight(UiStyles.dp(ctx, 52));
            row.setPadding(UiStyles.dp(ctx, 12), UiStyles.dp(ctx, 6),
                UiStyles.dp(ctx, 4), UiStyles.dp(ctx, 6));

            LinearLayout textCol = new LinearLayout(ctx);
            textCol.setOrientation(LinearLayout.VERTICAL);
            TextView title = new TextView(ctx);
            title.setText((position + 1) + ". " + t.attachment.name);
            title.setTextColor(active ? 0xFFFF7A1A : 0xFFECEEF2);
            title.setTextSize(14f);
            title.setSingleLine(true);
            title.setEllipsize(TextUtils.TruncateAt.MIDDLE);
            textCol.addView(title);

            if (!t.sourceLabel.isEmpty()) {
                TextView sub = new TextView(ctx);
                sub.setText(t.sourceLabel);
                sub.setTextColor(0xFF8F96A3);
                sub.setTextSize(11f);
                sub.setSingleLine(true);
                sub.setEllipsize(TextUtils.TruncateAt.END);
                textCol.addView(sub);
            }
            row.addView(textCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            ImageView jump = new ImageView(ctx);
            jump.setImageResource(R.drawable.ic_jump);
            jump.setScaleType(ImageView.ScaleType.CENTER);
            int jsz = UiStyles.dp(ctx, 44);
            jump.setOnClickListener(new OnClickListener() {
                @Override
                public void onClick(View v) {
                    Motion.spring(v);
                    close();
                    if (jumpListener != null) {
                        jumpListener.onJump(t);
                    }
                }
            });
            row.addView(jump, new LinearLayout.LayoutParams(jsz, jsz));

            row.setOnClickListener(new OnClickListener() {
                @Override
                public void onClick(View v) {
                    Motion.spring(v);
                    AudioPlayerService.playAt(ctx, position);
                }
            });
            return row;
        }
    }
}
