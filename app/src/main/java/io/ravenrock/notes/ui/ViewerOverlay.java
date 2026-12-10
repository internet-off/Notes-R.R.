package io.ravenrock.notes.ui;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

import io.ravenrock.notes.R;
import io.ravenrock.notes.store.SearchEngine;

public class ViewerOverlay extends LinearLayout {
    public interface OnJumpListener {
        void onJump(SearchEngine.Hit hit);
    }

    private final AppHost host;
    private final TextView kindView;
    private final TextView counterView;
    private final TextView mainTitle;
    private final TextView pathView;
    private final TextView timeView;
    private final List<SearchEngine.Hit> items = new ArrayList<SearchEngine.Hit>();
    private int index;
    private OnJumpListener jumpListener;

    public ViewerOverlay(Context ctx, AppHost host) {
        super(ctx);
        this.host = host;
        setOrientation(VERTICAL);
        setBackgroundColor(0xFF000000);
        setClickable(true);
        setVisibility(GONE);

        LinearLayout top = new LinearLayout(ctx);
        top.setOrientation(HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setBackgroundColor(0xFF12141A);
        top.setMinimumHeight(UiStyles.dp(ctx, 52));
        top.setPadding(UiStyles.dp(ctx, 4), 0, UiStyles.dp(ctx, 4), 0);

        ImageView closeBtn = new ImageView(ctx);
        closeBtn.setImageResource(R.drawable.ic_close);
        closeBtn.setScaleType(ImageView.ScaleType.CENTER);
        int sz = UiStyles.dp(ctx, 48);
        closeBtn.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                Motion.spring(v);
                hide();
            }
        });
        top.addView(closeBtn, new LayoutParams(sz, sz));

        LinearLayout info = new LinearLayout(ctx);
        info.setOrientation(VERTICAL);
        kindView = new TextView(ctx);
        kindView.setTextColor(0xFFECEEF2);
        kindView.setTextSize(14f);
        info.addView(kindView);

        counterView = new TextView(ctx);
        counterView.setTextColor(0xFF8F96A3);
        counterView.setTextSize(12f);
        info.addView(counterView);
        top.addView(info, new LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        ImageView jumpBtn = new ImageView(ctx);
        jumpBtn.setImageResource(R.drawable.ic_jump);
        jumpBtn.setScaleType(ImageView.ScaleType.CENTER);
        jumpBtn.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                Motion.spring(v);
                if (!items.isEmpty() && jumpListener != null) {
                    SearchEngine.Hit h = items.get(index);
                    hide();
                    jumpListener.onJump(h);
                }
            }
        });
        top.addView(jumpBtn, new LayoutParams(sz, sz));
        addView(top, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout body = new LinearLayout(ctx);
        body.setOrientation(VERTICAL);
        body.setGravity(Gravity.CENTER);
        int pad = UiStyles.dp(ctx, 20);
        body.setPadding(pad, pad, pad, pad);

        LinearLayout card = new LinearLayout(ctx);
        card.setOrientation(VERTICAL);
        int cp = UiStyles.dp(ctx, 16);
        card.setPadding(cp, cp, cp, cp);
        UiStyles.styleCard(card, ctx, false);

        mainTitle = new TextView(ctx);
        mainTitle.setTextSize(17f);
        mainTitle.setMaxLines(6);
        mainTitle.setEllipsize(TextUtils.TruncateAt.END);
        card.addView(mainTitle);

        pathView = new TextView(ctx);
        pathView.setTextColor(0xFF8F96A3);
        pathView.setTextSize(13f);
        pathView.setPadding(0, UiStyles.dp(ctx, 8), 0, 0);
        card.addView(pathView);

        timeView = new TextView(ctx);
        timeView.setTextColor(0xFF8F96A3);
        timeView.setTextSize(12f);
        timeView.setPadding(0, UiStyles.dp(ctx, 4), 0, UiStyles.dp(ctx, 12));
        card.addView(timeView);

        TextView openBtn = UiStyles.makeActionText(ctx, "Открыть", 0xFFFF7A1A);
        openBtn.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                Motion.spring(v);
                openCurrent();
            }
        });
        card.addView(openBtn);
        body.addView(card, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        bindSwipe(body);
        addView(body, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
    }

    public void setOnJumpListener(OnJumpListener l) {
        jumpListener = l;
    }

    public boolean isOpen() {
        return getVisibility() == VISIBLE;
    }

    public void show(List<SearchEngine.Hit> list, int startIndex) {
        if (list == null || list.isEmpty()) {
            return;
        }
        items.clear();
        items.addAll(list);
        index = Math.max(0, Math.min(startIndex, items.size() - 1));
        setVisibility(VISIBLE);
        render();
    }

    public void hide() {
        setVisibility(GONE);
    }

    public void step(int delta) {
        if (items.size() <= 1) {
            return;
        }
        index = (index + delta + items.size()) % items.size();
        render();
    }

    private void render() {
        SearchEngine.Hit h = items.get(index);
        boolean isLink = SearchEngine.KIND_LINK.equals(h.kind);
        kindView.setText(isLink ? "Ссылка" : "Файл");
        counterView.setText((index + 1) + " / " + items.size());
        mainTitle.setText(h.title);
        mainTitle.setTextColor(isLink ? 0xFFFF7A1A : 0xFFECEEF2);
        pathView.setText(h.snippet);
        timeView.setText(h.timestamp > 0 ? TimeFormat.formatMessage(h.timestamp, h.timestamp) : "");
    }

    private void openCurrent() {
        if (items.isEmpty()) {
            return;
        }
        SearchEngine.Hit h = items.get(index);
        if (SearchEngine.KIND_LINK.equals(h.kind) && h.linkUrl != null) {
            try {
                getContext().startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(h.linkUrl)));
            } catch (Exception e) {
                host.showError("Не удалось открыть ссылку");
            }
        } else if (h.attachment != null) {
            if (h.attachment.isText()) host.openTextEditor(h.attachment);
            else FileOpener.open(getContext(), h.attachment, null);
        }
    }

    private void bindSwipe(View target) {
        final int slop = ViewConfiguration.get(getContext()).getScaledTouchSlop() * 3;
        target.setOnTouchListener(new OnTouchListener() {
            private float downX;

            @Override
            public boolean onTouch(View v, MotionEvent ev) {
                int act = ev.getActionMasked();
                if (act == MotionEvent.ACTION_DOWN) {
                    downX = ev.getX();
                    return true;
                }
                if (act == MotionEvent.ACTION_UP) {
                    float dx = ev.getX() - downX;
                    if (Math.abs(dx) > slop) {
                        step(dx < 0 ? 1 : -1);
                    }
                    return true;
                }
                return false;
            }
        });
    }
}
