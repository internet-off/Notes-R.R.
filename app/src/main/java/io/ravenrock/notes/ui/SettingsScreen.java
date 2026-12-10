package io.ravenrock.notes.ui;

import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import io.ravenrock.notes.store.Prefs;

public class SettingsScreen extends BaseScreen {
    private final LinearLayout root;

    public SettingsScreen(final Context ctx, final AppHost host) {
        root = new LinearLayout(ctx);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = UiStyles.dp(ctx, 12);
        root.setPadding(pad, pad, pad, pad);

        LinearLayout trashCard = new LinearLayout(ctx);
        trashCard.setOrientation(LinearLayout.HORIZONTAL);
        trashCard.setGravity(Gravity.CENTER_VERTICAL);
        trashCard.setMinimumHeight(UiStyles.dp(ctx, 48));
        trashCard.setPadding(pad, pad, pad, pad);
        UiStyles.styleCard(trashCard, ctx, false);
        TextView trashLabel = new TextView(ctx);
        trashLabel.setText("Корзина");
        trashLabel.setTextColor(0xFFECEEF2);
        trashLabel.setTextSize(16f);
        trashCard.addView(trashLabel, new LinearLayout.LayoutParams(
            0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView trashCnt = new TextView(ctx);
        trashCnt.setText(String.valueOf(host.store().trash.size()));
        trashCnt.setTextColor(0xFFFF7A1A);
        trashCnt.setTextSize(14f);
        trashCard.addView(trashCnt);
        trashCard.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Motion.spring(v);
                host.openTrash();
            }
        });
        root.addView(trashCard);

        LinearLayout viewerCard = new LinearLayout(ctx);
        viewerCard.setOrientation(LinearLayout.VERTICAL);
        viewerCard.setPadding(pad, pad, pad, pad);
        UiStyles.styleCard(viewerCard, ctx, false);
        TextView vTitle = new TextView(ctx);
        vTitle.setText("Просмотр изображений");
        vTitle.setTextColor(0xFFECEEF2);
        vTitle.setTextSize(16f);
        viewerCard.addView(vTitle);
        final TextView vVal = new TextView(ctx);
        vVal.setTextSize(14f);
        vVal.setPadding(0, UiStyles.dp(ctx, 4), 0, 0);
        paintViewer(ctx, vVal);
        viewerCard.addView(vVal);
        viewerCard.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Motion.spring(v);
                boolean next = !Prefs.useBuiltinImageViewer(ctx);
                Prefs.setBuiltinImageViewer(ctx, next);
                paintViewer(ctx, vVal);
            }
        });
        LinearLayout.LayoutParams vp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        vp.topMargin = UiStyles.dp(ctx, 10);
        root.addView(viewerCard, vp);
    }

    private void paintViewer(Context ctx, TextView tv) {
        boolean builtin = Prefs.useBuiltinImageViewer(ctx);
        tv.setText(builtin ? "Встроенный" : "Системный");
        tv.setTextColor(0xFFFF7A1A);
    }

    @Override
    public View getView() {
        return root;
    }

    @Override
    public boolean onEscapeOrBack() {
        return false;
    }
}
