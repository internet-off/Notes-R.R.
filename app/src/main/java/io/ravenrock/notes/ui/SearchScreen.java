package io.ravenrock.notes.ui;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.PopupWindow;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

import io.ravenrock.notes.R;
import io.ravenrock.notes.model.Attachment;
import io.ravenrock.notes.model.Section;
import io.ravenrock.notes.store.AudioPlayerService;
import io.ravenrock.notes.store.AudioQueue;
import io.ravenrock.notes.store.AudioTrack;
import io.ravenrock.notes.store.Prefs;
import io.ravenrock.notes.store.SearchEngine;

public class SearchScreen extends BaseScreen implements AudioPlayerService.Listener {
    private static final String[] TAB_NAMES = new String[]{"Все", "Фото", "Файлы", "Музыка", "Ссылки"};

    private final Context ctx;
    private final AppHost host;
    private final LinearLayout root;
    private final TextView secBtn;
    private final TextView[] tabBtns = new TextView[5];
    private final TextView hintView;
    private final BaseAdapter adapter;
    private final List<SearchEngine.Hit> hits = new ArrayList<SearchEngine.Hit>();
    private String query;
    private PopupWindow secPopup;
    private int secIndex = -1;
    private int activeTab = SearchEngine.TAB_ALL;

    public SearchScreen(Context ctx, AppHost host, String initialQuery) {
        this.ctx = ctx;
        this.host = host;
        this.query = initialQuery == null ? "" : initialQuery;
        root = new LinearLayout(ctx);
        root.setOrientation(LinearLayout.VERTICAL);

        LinearLayout top = new LinearLayout(ctx);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        secBtn = UiStyles.makeActionText(ctx, "Все разделы", 0xFFFF7A1A);
        secBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Motion.spring(v);
                cycleSection();
            }
        });
        top.addView(secBtn);
        root.addView(top);

        android.widget.HorizontalScrollView tabScroll = new android.widget.HorizontalScrollView(ctx);
        tabScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout tabs = new LinearLayout(ctx);
        tabs.setOrientation(LinearLayout.HORIZONTAL);
        int tp = UiStyles.dp(ctx, 8);
        tabs.setPadding(tp, 0, tp, UiStyles.dp(ctx, 4));
        for (int i = 0; i < 5; i++) {
            final int idx = i;
            TextView tv = new TextView(ctx);
            tv.setText(TAB_NAMES[i]);
            tv.setTextSize(13f);
            tv.setGravity(Gravity.CENTER);
            tv.setMinimumHeight(UiStyles.dp(ctx, 38));
            int hp = UiStyles.dp(ctx, 14);
            tv.setPadding(hp, 0, hp, 0);
            tv.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    Motion.spring(v);
                    activeTab = idx;
                    paintTabs();
                    runSearch(query);
                }
            });
            tabBtns[i] = tv;
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            if (i > 0) {
                lp.leftMargin = UiStyles.dp(ctx, 6);
            }
            tabs.addView(tv, lp);
        }
        tabScroll.addView(tabs);
        root.addView(tabScroll);
        paintTabs();

        hintView = new TextView(ctx);
        hintView.setText("Введи запрос или выбери Фото / Файлы / Ссылки");
        hintView.setTextColor(0xFF8F96A3);
        hintView.setTextSize(14f);
        int hp = UiStyles.dp(ctx, 12);
        hintView.setPadding(hp, hp, hp, 0);
        root.addView(hintView);

        ListView list = UiStyles.makeListView(ctx, host.popup());
        adapter = new HitAdapter();
        list.setAdapter(adapter);
        root.addView(list, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        AudioPlayerService.addListener(this);
        runSearch(this.query);
    }

    private void paintTabs() {
        for (int i = 0; i < 5; i++) {
            boolean on = i == activeTab;
            GradientDrawable bg = new GradientDrawable();
            bg.setColor(on ? 0xFFFF7A1A : 0xFF12141A);
            bg.setStroke(Math.max(1, UiStyles.dp(ctx, 1)), on ? 0xFFFF7A1A : 0xFF222630);
            bg.setCornerRadius(UiStyles.dp(ctx, 18));
            tabBtns[i].setBackground(bg);
            tabBtns[i].setTextColor(on ? 0xFF000000 : 0xFFECEEF2);
        }
    }

    @Override
    public View getView() {
        return root;
    }

    @Override
    public void onAudioStateChanged() {
        adapter.notifyDataSetChanged();
    }

    @Override
    public boolean onEscapeOrBack() {
        if (host.popup().isShowing()) {
            host.popup().dismiss();
            return true;
        }
        if (secPopup != null && secPopup.isShowing()) {
            secPopup.dismiss();
            return true;
        }
        return false;
    }

    public void runSearch(String nextQuery) {
        query = nextQuery == null ? "" : nextQuery;
        hits.clear();
        hits.addAll(SearchEngine.search(host.store(), query, currentSectionId(), activeTab));
        hintView.setVisibility(hits.isEmpty() ? View.VISIBLE : View.GONE);
        hintView.setText("Ничего не найдено");
        adapter.notifyDataSetChanged();
    }

    private void cycleSection() {
        final List<Section> list = host.store().sections;
        List<String> labels = new ArrayList<String>();
        labels.add("Все разделы");
        for (int i = 0; i < list.size(); i++) {
            labels.add(list.get(i).title);
        }
        secPopup = RadioDropdown.show(ctx, secBtn, labels, secIndex + 1,
            new RadioDropdown.OnPickListener() {
                @Override
                public void onPick(int index) {
                    secIndex = index - 1;
                    secBtn.setText(secIndex < 0 ? "Все разделы" : list.get(secIndex).title);
                    runSearch(query);
                }
            });
    }

    private String currentSectionId() {
        List<Section> list = host.store().sections;
        if (secIndex < 0 || secIndex >= list.size()) {
            return null;
        }
        return list.get(secIndex).id;
    }
    private void openHitPrimary(final SearchEngine.Hit h) {
        if (SearchEngine.KIND_SECTION.equals(h.kind)) {
            host.openSection(h.sectionId);
            return;
        }
        if (SearchEngine.KIND_PHOTO.equals(h.kind) && h.attachment != null) {
            final List<BranchImage> gallery = new ArrayList<BranchImage>();
            int startIdx = 0;
            for (int i = 0; i < hits.size(); i++) {
                SearchEngine.Hit item = hits.get(i);
                if (SearchEngine.KIND_PHOTO.equals(item.kind) && item.attachment != null) {
                    if (item == h) {
                        startIdx = gallery.size();
                    }
                    gallery.add(new BranchImage(item.attachment, item.messageId, gallery.size() + 1));
                }
            }
            if (Prefs.useBuiltinImageViewer(ctx)) {
                host.openImageOverlay(gallery, startIdx);
                return;
            }
            final int chosenStart = startIdx;
            FileOpener.open(ctx, h.attachment, new FileOpener.ImageFallback() {
                @Override
                public void openImage(Attachment ignored) {
                    host.openImageOverlay(gallery, chosenStart);
                }
            });
            return;
        }
        if (SearchEngine.KIND_FILE.equals(h.kind) || SearchEngine.KIND_LINK.equals(h.kind)) {
            int startIdx = Math.max(0, hits.indexOf(h));
            host.openViewerOverlay(new ArrayList<SearchEngine.Hit>(hits), startIdx);
            return;
        }
        host.openBranch(h.sectionId, h.branchId, h.messageId);
    }

    private void playFromSearch(Attachment a) {
        AudioTrack cur = AudioPlayerService.getCurrentTrack();
        if (cur != null && cur.attachment.id.equals(a.id)) {
            AudioPlayerService.toggle(ctx);
            return;
        }
        AudioQueue.Built built = AudioQueue.buildFromSearch(host.files(), hits, a.id);
        AudioPlayerService.startQueue(ctx, host.store(), host.files(), null, built.tracks, built.startIndex);
    }

    private class HitAdapter extends BaseAdapter {
        @Override
        public int getCount() {
            return hits.size();
        }

        @Override
        public Object getItem(int position) {
            return hits.get(position);
        }

        @Override
        public long getItemId(int position) {
            return position;
        }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            final SearchEngine.Hit h = hits.get(position);
            LinearLayout card = new LinearLayout(ctx);
            card.setOrientation(LinearLayout.HORIZONTAL);
            card.setGravity(Gravity.CENTER_VERTICAL);
            int p = UiStyles.dp(ctx, 10);
            card.setPadding(p, p, p, p);
            UiStyles.styleCard(card, ctx, false);

            if (h.attachment != null && h.attachment.isAudio()) {
                ImageView playBtn = new ImageView(ctx);
                boolean playingThis = AudioPlayerService.isPlayingAttachment(h.attachment.id);
                playBtn.setImageResource(playingThis ? R.drawable.ic_pause : R.drawable.ic_play);
                playBtn.setScaleType(ImageView.ScaleType.CENTER);
                int psz = UiStyles.dp(ctx, 44);
                LinearLayout.LayoutParams pp = new LinearLayout.LayoutParams(psz, psz);
                pp.rightMargin = UiStyles.dp(ctx, 6);
                playBtn.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        Motion.spring(v);
                        playFromSearch(h.attachment);
                    }
                });
                card.addView(playBtn, pp);
            } else if (SearchEngine.KIND_PHOTO.equals(h.kind) && h.attachment != null) {
                ImageView iv = new ImageView(ctx);
                Bitmap bmp = host.images().getThumb(h.attachment.id,
                    host.files().fileFor(h.attachment.id));
                if (bmp != null) {
                    iv.setImageBitmap(bmp);
                } else {
                    iv.setBackgroundColor(0xFF12141A);
                }
                iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
                int sz = UiStyles.dp(ctx, 52);
                LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(sz, sz);
                ip.rightMargin = UiStyles.dp(ctx, 10);
                card.addView(iv, ip);
            }

            LinearLayout col = new LinearLayout(ctx);
            col.setOrientation(LinearLayout.VERTICAL);
            TextView title = new TextView(ctx);
            title.setText(h.title);
            title.setTextColor(SearchEngine.KIND_LINK.equals(h.kind) ? 0xFFFF7A1A : 0xFFECEEF2);
            title.setTextSize(15f);
            title.setSingleLine(true);
            title.setEllipsize(TextUtils.TruncateAt.MIDDLE);
            col.addView(title);

            if (h.snippet != null && !h.snippet.isEmpty()) {
                TextView sub = new TextView(ctx);
                sub.setText(h.snippet);
                sub.setTextColor(0xFF8F96A3);
                sub.setTextSize(12f);
                sub.setMaxLines(2);
                sub.setEllipsize(TextUtils.TruncateAt.END);
                col.addView(sub);
            }
            card.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            if (h.messageId != null && (h.attachment != null || h.linkUrl != null)) {
                ImageView jump = new ImageView(ctx);
                jump.setImageResource(R.drawable.ic_jump);
                jump.setScaleType(ImageView.ScaleType.CENTER);
                int jsz = UiStyles.dp(ctx, 44);
                jump.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        Motion.spring(v);
                        host.openBranch(h.sectionId, h.branchId, h.messageId);
                    }
                });
                card.addView(jump, new LinearLayout.LayoutParams(jsz, jsz));
            }

            card.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    Motion.spring(v);
                    openHitPrimary(h);
                }
            });
            return card;
        }
    }
}
