package io.ravenrock.notes.ui;

import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;

public class SelectionBar extends LinearLayout {
    private final TextView closeBtn;
    private final TextView countView;
    private final LinearLayout actionsRow;

    public SelectionBar(Context ctx) {
        super(ctx);
        setOrientation(HORIZONTAL);
        setGravity(Gravity.CENTER_VERTICAL);
        setBackgroundColor(0xFF12141A);
        setMinimumHeight(UiStyles.dp(ctx, 52));
        int h = UiStyles.dp(ctx, 8);
        setPadding(h, 0, h, 0);
        setVisibility(GONE);

        closeBtn = UiStyles.makeActionText(ctx, "✕", 0xFFECEEF2);
        addView(closeBtn);

        countView = new TextView(ctx);
        countView.setTextColor(0xFFFF7A1A);
        countView.setTextSize(16f);
        countView.setPadding(UiStyles.dp(ctx, 4), 0, UiStyles.dp(ctx, 12), 0);
        addView(countView);

        HorizontalScrollView scroll = new HorizontalScrollView(ctx);
        scroll.setHorizontalScrollBarEnabled(false);
        actionsRow = new LinearLayout(ctx);
        actionsRow.setOrientation(HORIZONTAL);
        actionsRow.setGravity(Gravity.CENTER_VERTICAL);
        scroll.addView(actionsRow);
        addView(scroll, new LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
    }

    public void show(int count, List<ContextPopup.Action> actions,
            final Runnable onClose, final ContextPopup.OnActionListener listener) {
        if (count <= 0 || actions == null || actions.isEmpty()) {
            hide();
            return;
        }
        countView.setText(String.valueOf(count));
        closeBtn.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                Motion.spring(v);
                if (onClose != null) {
                    onClose.run();
                }
            }
        });
        actionsRow.removeAllViews();
        Context ctx = getContext();
        for (int i = 0; i < actions.size(); i++) {
            final ContextPopup.Action a = actions.get(i);
            TextView btn = UiStyles.makeActionText(ctx, a.label,
                a.danger ? 0xFFFF5C5C : 0xFFECEEF2);
            btn.setOnClickListener(new OnClickListener() {
                @Override
                public void onClick(View v) {
                    Motion.spring(v);
                    if (listener != null) {
                        listener.onAction(a.id);
                    }
                }
            });
            actionsRow.addView(btn);
        }
        setVisibility(VISIBLE);
    }

    public void hide() {
        actionsRow.removeAllViews();
        setVisibility(GONE);
    }
}
