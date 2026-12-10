package io.ravenrock.notes.ui;

import android.app.Activity;
import android.app.NotificationManager;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;

import io.ravenrock.notes.model.Section;
import io.ravenrock.notes.store.ArchiveImporter;
import io.ravenrock.notes.store.ArchiveStore;
import io.ravenrock.notes.store.Prefs;

public class SettingsScreen extends BaseScreen {
    private final LinearLayout root;
    private final TextView notifVal;

    public SettingsScreen(final Context ctx, final AppHost host) {
        root = new LinearLayout(ctx);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = UiStyles.dp(ctx, 12);
        root.setPadding(pad, pad, pad, pad);

        LinearLayout trashCard = makeCard(ctx, pad, false);
        trashCard.setOrientation(LinearLayout.HORIZONTAL);
        trashCard.setGravity(Gravity.CENTER_VERTICAL);
        trashCard.setMinimumHeight(UiStyles.dp(ctx, 48));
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

        LinearLayout viewerCard = makeCard(ctx, pad, true);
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
        root.addView(viewerCard);

        LinearLayout notifCard = makeCard(ctx, pad, true);
        TextView nTitle = new TextView(ctx);
        nTitle.setText("Уведомления (мини-плеер)");
        nTitle.setTextColor(0xFFECEEF2);
        nTitle.setTextSize(16f);
        notifCard.addView(nTitle);
        notifVal = new TextView(ctx);
        notifVal.setTextSize(14f);
        notifVal.setPadding(0, UiStyles.dp(ctx, 4), 0, 0);
        paintNotif(ctx);
        notifCard.addView(notifVal);
        notifCard.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Motion.spring(v);
                requestNotifAccess(ctx);
            }
        });
        root.addView(notifCard);

        LinearLayout exportCard = makeCard(ctx, pad, true);
        TextView exTitle = new TextView(ctx);
        exTitle.setText("Экспорт всей карты");
        exTitle.setTextColor(0xFFECEEF2);
        exTitle.setTextSize(16f);
        exportCard.addView(exTitle);
        TextView exSub = new TextView(ctx);
        exSub.setText("Разделы, ветки, сообщения и вложения в .rrnotes");
        exSub.setTextColor(0xFF8F96A3);
        exSub.setTextSize(13f);
        exportCard.addView(exSub);
        exportCard.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Motion.spring(v);
                host.exportArchive("notes-full.rrnotes", new ArchiveCallback.ExportWriter() {
                    @Override
                    public void writeTo(OutputStream out) throws Exception {
                        ArchiveStore.exportSections(host.store(), host.files(),
                            new ArrayList<Section>(host.store().sections), out);
                    }
                });
            }
        });
        root.addView(exportCard);

        LinearLayout importCard = makeCard(ctx, pad, true);
        TextView imTitle = new TextView(ctx);
        imTitle.setText("Импорт архива .rrnotes");
        imTitle.setTextColor(0xFFFF7A1A);
        imTitle.setTextSize(16f);
        importCard.addView(imTitle);
        TextView imSub = new TextView(ctx);
        imSub.setText("Добавить разделы, ветки или сообщения с файлами");
        imSub.setTextColor(0xFF8F96A3);
        imSub.setTextSize(13f);
        importCard.addView(imSub);
        importCard.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Motion.spring(v);
                host.importArchive(new ArchiveCallback.ImportReader() {
                    @Override
                    public void readFrom(InputStream in) throws Exception {
                        ArchiveImporter.importZip(host.store(), host.files(), in, null, null);
                    }
                });
            }
        });
        root.addView(importCard);
    }

    private void requestNotifAccess(Context ctx) {
        if (Build.VERSION.SDK_INT >= 33 && ctx instanceof Activity) {
            ((Activity) ctx).requestPermissions(
                new String[]{"android.permission.POST_NOTIFICATIONS"}, 201);
        }
        if (!isNotifAllowed(ctx)) {
            Intent intent = new Intent();
            if (Build.VERSION.SDK_INT >= 26) {
                intent.setAction(Settings.ACTION_APP_NOTIFICATION_SETTINGS);
                intent.putExtra(Settings.EXTRA_APP_PACKAGE, ctx.getPackageName());
            } else {
                intent.setAction(Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
                intent.setData(Uri.fromParts("package", ctx.getPackageName(), null));
            }
            ctx.startActivity(intent);
        }
        paintNotif(ctx);
    }

    private boolean isNotifAllowed(Context ctx) {
        if (Build.VERSION.SDK_INT >= 24) {
            NotificationManager nm = (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
            return nm == null || nm.areNotificationsEnabled();
        }
        return true;
    }

    private void paintNotif(Context ctx) {
        boolean ok = isNotifAllowed(ctx);
        notifVal.setText(ok ? "Разрешены" : "Запросить доступ");
        notifVal.setTextColor(ok ? 0xFFFF7A1A : 0xFFFF5C5C);
    }

    private LinearLayout makeCard(Context ctx, int pad, boolean topGap) {
        LinearLayout card = new LinearLayout(ctx);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(pad, pad, pad, pad);
        UiStyles.styleCard(card, ctx, false);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        if (topGap) {
            lp.topMargin = UiStyles.dp(ctx, 10);
        }
        card.setLayoutParams(lp);
        return card;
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
