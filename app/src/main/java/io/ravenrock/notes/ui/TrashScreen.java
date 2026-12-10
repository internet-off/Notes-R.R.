package io.ravenrock.notes.ui;

import android.content.Context;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

import io.ravenrock.notes.model.Branch;
import io.ravenrock.notes.model.Section;
import io.ravenrock.notes.model.TrashItem;
import io.ravenrock.notes.store.TrashRestore;

public class TrashScreen extends BaseScreen {
    private final Context ctx;
    private final AppHost host;
    private final LinearLayout root;
    private final LinearLayout panel;
    private final BaseAdapter adapter;

    public TrashScreen(Context ctx, AppHost host) {
        this.ctx = ctx;
        this.host = host;
        root = new LinearLayout(ctx);
        root.setOrientation(LinearLayout.VERTICAL);

        LinearLayout top = new LinearLayout(ctx);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setBackgroundColor(0xFF14161A);
        TextView title = UiStyles.makeActionText(ctx, "Корзина", 0xFFECEEF2);
        top.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView clearBtn = UiStyles.makeActionText(ctx, "Очистить", 0xFFFF5C5C);
        clearBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Motion.spring(v);
                if (!host.store().trash.isEmpty()) {
                    confirmClearAll();
                }
            }
        });
        top.addView(clearBtn);
        root.addView(top);

        panel = new LinearLayout(ctx);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setBackgroundColor(0xFF1B1F27);
        int pp = UiStyles.dp(ctx, 8);
        panel.setPadding(pp, pp, pp, pp);
        panel.setVisibility(View.GONE);
        root.addView(panel);

        ListView list = UiStyles.makeListView(ctx, host.popup());
        adapter = new TrashAdapter();
        list.setAdapter(adapter);
        root.addView(list, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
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
        if (panel.getVisibility() == View.VISIBLE) {
            panel.setVisibility(View.GONE);
            return true;
        }
        return false;
    }
    private void confirmClearAll() {
        panel.removeAllViews();
        TextView msg = UiStyles.makeActionText(ctx, "Очистить корзину навсегда?", 0xFFECEEF2);
        panel.addView(msg);
        LinearLayout bar = new LinearLayout(ctx);
        TextView yes = UiStyles.makeActionText(ctx, "Удалить всё", 0xFFFF5C5C);
        yes.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Motion.spring(v);
                TrashRestore.purgeAll(host.store(), host.files());
                panel.setVisibility(View.GONE);
                saveAndRefresh();
            }
        });
        TextView no = UiStyles.makeActionText(ctx, "Отмена", 0xFF8F96A3);
        no.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Motion.spring(v);
                panel.setVisibility(View.GONE);
            }
        });
        bar.addView(yes);
        bar.addView(no);
        panel.addView(bar);
        panel.setVisibility(View.VISIBLE);
    }

    private void confirmPurgeOne(final TrashItem item) {
        panel.removeAllViews();
        TextView msg = UiStyles.makeActionText(ctx, "Удалить навсегда?", 0xFFECEEF2);
        panel.addView(msg);
        LinearLayout bar = new LinearLayout(ctx);
        TextView yes = UiStyles.makeActionText(ctx, "Удалить", 0xFFFF5C5C);
        yes.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Motion.spring(v);
                TrashRestore.purgeItem(host.store(), host.files(), item);
                panel.setVisibility(View.GONE);
                saveAndRefresh();
            }
        });
        TextView no = UiStyles.makeActionText(ctx, "Отмена", 0xFF8F96A3);
        no.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Motion.spring(v);
                panel.setVisibility(View.GONE);
            }
        });
        bar.addView(yes);
        bar.addView(no);
        panel.addView(bar);
        panel.setVisibility(View.VISIBLE);
    }

    private void startRestore(final TrashItem item) {
        if (TrashItem.TYPE_BRANCH.equals(item.type) && item.branch != null
                && TrashRestore.findSection(host.store(), item.branch.sectionId) == null) {
            pickSectionForRestore(item);
            return;
        }
        if (TrashItem.TYPE_MESSAGE.equals(item.type)
                && TrashRestore.findBranch(host.store(), item.branchId) == null) {
            pickBranchForRestore(item);
            return;
        }
        doRestore(item, null, null);
    }

    private void doRestore(TrashItem item, String secId, String brId) {
        try {
            TrashRestore.restore(host.store(), item, secId, brId);
            panel.setVisibility(View.GONE);
            saveAndRefresh();
        } catch (Exception e) {
            host.showError("Ошибка восстановления: " + e.getMessage());
        }
    }

    private void saveAndRefresh() {
        try {
            host.store().saveIndex();
            host.refreshTrashCount();
            adapter.notifyDataSetChanged();
        } catch (Exception e) {
            host.showError("Ошибка сохранения: " + e.getMessage());
        }
    }
    private void pickSectionForRestore(final TrashItem item) {
        panel.removeAllViews();
        TextView auto = UiStyles.makeActionText(ctx, "Создать минимальный раздел", 0xFFFF7A1A);
        auto.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Motion.spring(v);
                doRestore(item, null, null);
            }
        });
        panel.addView(auto);
        for (int i = 0; i < host.store().sections.size(); i++) {
            final Section s = host.store().sections.get(i);
            TextView pick = UiStyles.makeActionText(ctx, "В: " + s.title, 0xFFECEEF2);
            pick.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    Motion.spring(v);
                    doRestore(item, s.id, null);
                }
            });
            panel.addView(pick);
        }
        panel.setVisibility(View.VISIBLE);
    }

    private void pickBranchForRestore(final TrashItem item) {
        panel.removeAllViews();
        TextView auto = UiStyles.makeActionText(ctx, "Создать минимальную ветку", 0xFFFF7A1A);
        auto.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Motion.spring(v);
                doRestore(item, null, null);
            }
        });
        panel.addView(auto);
        for (int i = 0; i < host.store().branches.size(); i++) {
            final Branch b = host.store().branches.get(i);
            TextView pick = UiStyles.makeActionText(ctx, "В: " + b.title, 0xFFECEEF2);
            pick.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    Motion.spring(v);
                    doRestore(item, b.sectionId, b.id);
                }
            });
            panel.addView(pick);
        }
        panel.setVisibility(View.VISIBLE);
    }

    private class TrashAdapter extends BaseAdapter {
        @Override
        public int getCount() {
            return host.store().trash.size();
        }

        @Override
        public Object getItem(int position) {
            return host.store().trash.get(position);
        }

        @Override
        public long getItemId(int position) {
            return position;
        }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            final TrashItem item = host.store().trash.get(position);
            LinearLayout card = new LinearLayout(ctx);
            card.setOrientation(LinearLayout.VERTICAL);
            int p = UiStyles.dp(ctx, 12);
            card.setPadding(p, p, p, p);
            UiStyles.styleCard(card, ctx, false);
            TextView path = new TextView(ctx);
            path.setText(item.originPath);
            path.setTextColor(0xFF8F96A3);
            path.setTextSize(12f);
            card.addView(path);
            TextView label = new TextView(ctx);
            label.setText(summaryOf(item));
            label.setTextColor(0xFFECEEF2);
            label.setTextSize(15f);
            card.addView(label);
            LinearLayout bar = new LinearLayout(ctx);
            TextView restore = UiStyles.makeActionText(ctx, "Восстановить", 0xFFFF7A1A);
            restore.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    Motion.spring(v);
                    startRestore(item);
                }
            });
            TextView purge = UiStyles.makeActionText(ctx, "Удалить", 0xFFFF5C5C);
            purge.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    Motion.spring(v);
                    confirmPurgeOne(item);
                }
            });
            bar.addView(restore);
            bar.addView(purge);
            card.addView(bar);
            return card;
        }
    }

    private String summaryOf(TrashItem item) {
        if (TrashItem.TYPE_SECTION.equals(item.type) && item.section != null) {
            return "Раздел: " + item.section.title;
        }
        if (TrashItem.TYPE_BRANCH.equals(item.type) && item.branch != null) {
            return "Ветка: " + item.branch.title;
        }
        if (item.message != null && !item.message.text.isEmpty()) {
            return item.message.text;
        }
        return "Сообщение с файлами";
    }
}
