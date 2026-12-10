package io.ravenrock.notes.ui;

import android.content.Context;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

import io.ravenrock.notes.model.Branch;
import io.ravenrock.notes.model.Section;
import io.ravenrock.notes.model.TrashItem;
import io.ravenrock.notes.store.TrashRestore;

public class TrashScreen extends BaseScreen {
    private final Context ctx;
    private final AppHost host;
    private final SelectionTracker sel = new SelectionTracker();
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
        TextView restoreAllBtn = UiStyles.makeActionText(ctx, "Восстановить всё", 0xFFFF7A1A);
        restoreAllBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Motion.spring(v);
                if (!host.store().trash.isEmpty()) {
                    restoreList(new ArrayList<TrashItem>(host.store().trash));
                }
            }
        });
        top.addView(restoreAllBtn);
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
        if (sel.isActive()) {
            sel.clear();
            adapter.notifyDataSetChanged();
            return true;
        }
        return false;
    }
    @Override
    public void onSelectAll() {
        List<String> ids = new ArrayList<String>();
        for (int i = 0; i < host.store().trash.size(); i++) {
            ids.add(host.store().trash.get(i).id);
        }
        sel.selectAll(ids);
        adapter.notifyDataSetChanged();
    }

    @Override
    public void onTrashSelected() {
        List<TrashItem> picked = selectedItems();
        if (!picked.isEmpty()) {
            confirmPurge(picked);
        }
    }

    private List<TrashItem> selectedItems() {
        List<TrashItem> out = new ArrayList<TrashItem>();
        List<String> ids = sel.getOrderedIds();
        for (int i = 0; i < ids.size(); i++) {
            String id = ids.get(i);
            for (int j = 0; j < host.store().trash.size(); j++) {
                TrashItem t = host.store().trash.get(j);
                if (id.equals(t.id)) {
                    out.add(t);
                    break;
                }
            }
        }
        return out;
    }

    private void restoreList(List<TrashItem> items) {
        if (items.size() == 1) {
            startRestore(items.get(0));
            return;
        }
        String[] order = new String[]{
            TrashItem.TYPE_SECTION, TrashItem.TYPE_BRANCH, TrashItem.TYPE_MESSAGE
        };
        try {
            for (int k = 0; k < order.length; k++) {
                for (int i = 0; i < items.size(); i++) {
                    TrashItem t = items.get(i);
                    if (order[k].equals(t.type) && host.store().trash.contains(t)) {
                        TrashRestore.restore(host.store(), t, null, null);
                    }
                }
            }
            sel.clear();
            panel.setVisibility(View.GONE);
            saveAndRefresh();
        } catch (Exception e) {
            host.showError("Ошибка восстановления: " + e.getMessage());
        }
    }

    private void confirmClearAll() {
        panel.removeAllViews();
        panel.addView(UiStyles.makeActionText(ctx, "Очистить корзину навсегда?", 0xFFECEEF2));
        LinearLayout bar = new LinearLayout(ctx);
        TextView yes = UiStyles.makeActionText(ctx, "Удалить всё", 0xFFFF5C5C);
        yes.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Motion.spring(v);
                TrashRestore.purgeAll(host.store(), host.files());
                sel.clear();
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

    private void confirmPurge(final List<TrashItem> items) {
        panel.removeAllViews();
        String q = items.size() == 1 ? "Удалить навсегда?" : "Удалить выбранное (" + items.size() + ")?";
        panel.addView(UiStyles.makeActionText(ctx, q, 0xFFECEEF2));
        LinearLayout bar = new LinearLayout(ctx);
        TextView yes = UiStyles.makeActionText(ctx, "Удалить", 0xFFFF5C5C);
        yes.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Motion.spring(v);
                for (int i = 0; i < items.size(); i++) {
                    TrashRestore.purgeItem(host.store(), host.files(), items.get(i));
                }
                sel.clear();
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
    private void startRestore(TrashItem item) {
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
            sel.clear();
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

    private void openMenu(View anchor, int rawX, int rawY, String id) {
        if (!sel.isSelected(id)) {
            sel.clear();
            sel.ensureSelected(id);
            adapter.notifyDataSetChanged();
        }
        List<ContextPopup.Action> acts = new ArrayList<ContextPopup.Action>();
        acts.add(new ContextPopup.Action("restore", "Восстановить", false));
        acts.add(new ContextPopup.Action("purge", "Удалить", true));
        if (sel.count() < host.store().trash.size()) {
            acts.add(new ContextPopup.Action("all", "Выбрать все", false));
        }
        acts.add(new ContextPopup.Action("clear", "Снять выбор", false));
        host.popup().show(anchor, rawX, rawY, acts, new ContextPopup.OnActionListener() {
            @Override
            public void onAction(String actionId) {
                if ("restore".equals(actionId)) {
                    restoreList(selectedItems());
                } else if ("purge".equals(actionId)) {
                    onTrashSelected();
                } else if ("all".equals(actionId)) {
                    onSelectAll();
                } else if ("clear".equals(actionId)) {
                    sel.clear();
                    adapter.notifyDataSetChanged();
                }
            }
        });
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
            UiStyles.styleCard(card, ctx, sel.isSelected(item.id));
            LinearLayout top = new LinearLayout(ctx);
            top.setOrientation(LinearLayout.HORIZONTAL);
            TextView path = new TextView(ctx);
            path.setText(item.originPath);
            path.setTextColor(0xFF8F96A3);
            path.setTextSize(12f);
            top.addView(path, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            TextView badge = new TextView(ctx);
            int sz = UiStyles.dp(ctx, 22);
            UiStyles.styleOrderBadge(badge, ctx, sel.orderOf(item.id));
            top.addView(badge, new LinearLayout.LayoutParams(sz, sz));
            card.addView(top);
            TextView label = new TextView(ctx);
            label.setText(summaryOf(item));
            label.setTextColor(0xFFECEEF2);
            label.setTextSize(15f);
            card.addView(label);
            ItemTouchTrigger.bind(card, new ItemTouchTrigger.Listener() {
                @Override
                public void onTap(View v) {
                    if (sel.isActive()) {
                        sel.toggle(item.id);
                        adapter.notifyDataSetChanged();
                    }
                }

                @Override
                public void onContext(View v, int rawX, int rawY) {
                    openMenu(v, rawX, rawY, item.id);
                }
            });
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
