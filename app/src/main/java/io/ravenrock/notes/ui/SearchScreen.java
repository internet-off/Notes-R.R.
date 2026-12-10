package io.ravenrock.notes.ui;

import android.content.Context;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.CheckBox;
import android.widget.CompoundButton;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.PopupWindow;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

import io.ravenrock.notes.model.Section;
import io.ravenrock.notes.store.SearchEngine;

public class SearchScreen extends BaseScreen {
    private final Context ctx;
    private final AppHost host;
    private final LinearLayout root;
    private final TextView secBtn;
    private final CheckBox filesBox;
    private final TextView hintView;
    private final BaseAdapter adapter;
    private final List<SearchEngine.Hit> hits = new ArrayList<SearchEngine.Hit>();
    private String query;
    private PopupWindow secPopup;
    private int secIndex = -1;

    public SearchScreen(Context ctx, AppHost host, String initialQuery) {
        this.ctx = ctx;
        this.host = host;
        this.query = initialQuery == null ? "" : initialQuery;
        root = new LinearLayout(ctx);
        root.setOrientation(LinearLayout.VERTICAL);

        LinearLayout filters = new LinearLayout(ctx);
        filters.setOrientation(LinearLayout.HORIZONTAL);
        filters.setBackgroundColor(0xFF14161A);
        secBtn = UiStyles.makeActionText(ctx, "Все разделы", 0xFFFF7A1A);
        secBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Motion.spring(v);
                cycleSection();
            }
        });
        filters.addView(secBtn, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        filesBox = new CheckBox(ctx);
        filesBox.setText("Только с файлами");
        filesBox.setTextColor(0xFFECEEF2);
        filesBox.setMinimumHeight(UiStyles.dp(ctx, 48));
        filesBox.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                runSearch(query);
            }
        });
        filters.addView(filesBox);
        root.addView(filters);

        hintView = new TextView(ctx);
        hintView.setText("Введи запрос или отметь «Только с файлами»");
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
        runSearch(this.query);
    }

    @Override
    public View getView() {
        return root;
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
        String secId = currentSectionId();
        boolean filesOnly = filesBox.isChecked();
        hits.clear();
        hits.addAll(SearchEngine.search(host.store(), query, secId, filesOnly));
        boolean emptyPrompt = query.trim().isEmpty() && !filesOnly;
        hintView.setVisibility(emptyPrompt ? View.VISIBLE : View.GONE);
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
            card.setOrientation(LinearLayout.VERTICAL);
            int p = UiStyles.dp(ctx, 12);
            card.setPadding(p, p, p, p);
            UiStyles.styleCard(card, ctx, false);
            TextView title = new TextView(ctx);
            title.setText(h.title);
            title.setTextColor(0xFFECEEF2);
            title.setTextSize(15f);
            card.addView(title);
            if (h.snippet != null && !h.snippet.isEmpty()) {
                TextView sub = new TextView(ctx);
                sub.setText(h.snippet);
                sub.setTextColor(0xFF8F96A3);
                sub.setTextSize(13f);
                card.addView(sub);
            }
            card.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    Motion.spring(v);
                    if (SearchEngine.KIND_SECTION.equals(h.kind)) {
                        host.openSection(h.sectionId);
                    } else {
                        host.openBranch(h.sectionId, h.branchId, h.messageId);
                    }
                }
            });
            return card;
        }
    }
}
