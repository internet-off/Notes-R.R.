package io.ravenrock.notes.ui;

import android.content.Context;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

import io.ravenrock.notes.model.Section;
import io.ravenrock.notes.store.AtomicFileIo;
import io.ravenrock.notes.store.Limits;
import io.ravenrock.notes.store.ListOps;
import io.ravenrock.notes.store.TrashOps;

public class SectionsScreen extends BaseScreen {
    private final Context ctx;
    private final AppHost host;
    private final SelectionTracker sel = new SelectionTracker();
    private final LinearLayout root;
    private final EditText titleIn;
    private final EditText descIn;
    private final BaseAdapter adapter;
    private String editingId;
    private EditText editTitle;
    private EditText editDesc;

    public SectionsScreen(Context ctx, AppHost host) {
        this.ctx = ctx;
        this.host = host;
        root = new LinearLayout(ctx);
        root.setOrientation(LinearLayout.VERTICAL);
        ListView list = UiStyles.makeListView(ctx, host.popup());
        adapter = new SectionAdapter();
        list.setAdapter(adapter);
        root.addView(list, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        View div = new View(ctx);
        div.setBackgroundColor(0xFF272B33);
        root.addView(div, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, UiStyles.dp(ctx, 1))));
        LinearLayout form = new LinearLayout(ctx);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setBackgroundColor(0xFF14161A);
        int p = UiStyles.dp(ctx, 8);
        form.setPadding(p, p, p, p);
        titleIn = UiStyles.makeInput(ctx, "Новый раздел");
        descIn = UiStyles.makeInput(ctx, "Описание");
        Limits.apply(titleIn, Limits.SECTION_TITLE);
        Limits.apply(descIn, Limits.SECTION_DESC);
        LinearLayout row = new LinearLayout(ctx);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.addView(titleIn, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView addBtn = UiStyles.makeActionText(ctx, "Создать", 0xFFFF7A1A);
        addBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Motion.spring(v);
                createSection();
            }
        });
        row.addView(addBtn);
        form.addView(row);
        LinearLayout.LayoutParams dp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dp.topMargin = UiStyles.dp(ctx, 6);
        form.addView(descIn, dp);
        root.addView(form);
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
        if (editingId != null) {
            editingId = null;
            adapter.notifyDataSetChanged();
            return true;
        }
        if (sel.isActive()) {
            sel.clear();
            adapter.notifyDataSetChanged();
            return true;
        }
        return false;
    }

    private void createSection() {
        String title = Limits.clamp(titleIn.getText().toString(), Limits.SECTION_TITLE);
        if (title.isEmpty()) {
            return;
        }
        String desc = Limits.clamp(descIn.getText().toString(), Limits.SECTION_DESC);
        host.store().sections.add(new Section(AtomicFileIo.newId(), title, desc));
        if (saveIndex()) {
            titleIn.setText("");
            descIn.setText("");
            adapter.notifyDataSetChanged();
        }
    }

    private boolean saveIndex() {
        try {
            host.store().saveIndex();
            host.refreshTrashCount();
            return true;
        } catch (Exception e) {
            host.showError("Ошибка сохранения: " + e.getMessage());
            return false;
        }
    }

    @Override
    public void onSelectAll() {
        List<String> ids = new ArrayList<String>();
        for (int i = 0; i < host.store().sections.size(); i++) {
            ids.add(host.store().sections.get(i).id);
        }
        sel.selectAll(ids);
        adapter.notifyDataSetChanged();
    }

    @Override
    public void onMoveStep(int delta) {
        if (sel.count() != 1) {
            return;
        }
        int idx = indexOfId(sel.getOrderedIds().get(0));
        if (ListOps.move(host.store().sections, idx, delta)) {
            saveIndex();
            adapter.notifyDataSetChanged();
        }
    }

    @Override
    public void onEditSelected() {
        if (sel.count() != 1) {
            return;
        }
        editingId = sel.getOrderedIds().get(0);
        sel.clear();
        adapter.notifyDataSetChanged();
    }
    @Override
    public void onTrashSelected() {
        if (!sel.isActive()) {
            return;
        }
        long now = System.currentTimeMillis();
        List<String> ids = sel.getOrderedIds();
        for (int i = 0; i < ids.size(); i++) {
            int idx = indexOfId(ids.get(i));
            if (idx >= 0) {
                TrashOps.trashSection(host.store(), host.store().sections.get(idx), now);
            }
        }
        sel.clear();
        saveIndex();
        adapter.notifyDataSetChanged();
    }

    @Override
    public void onSubmitActiveForm() {
        if (editingId != null) {
            saveEdit();
        } else {
            createSection();
        }
    }

    private void saveEdit() {
        int idx = indexOfId(editingId);
        if (idx < 0 || editTitle == null) {
            editingId = null;
            adapter.notifyDataSetChanged();
            return;
        }
        String t = Limits.clamp(editTitle.getText().toString(), Limits.SECTION_TITLE);
        if (t.isEmpty()) {
            return;
        }
        Section s = host.store().sections.get(idx);
        s.title = t;
        s.description = editDesc == null ? "" : Limits.clamp(editDesc.getText().toString(), Limits.SECTION_DESC);
        editingId = null;
        saveIndex();
        adapter.notifyDataSetChanged();
    }

    private int indexOfId(String id) {
        for (int i = 0; i < host.store().sections.size(); i++) {
            if (host.store().sections.get(i).id.equals(id)) {
                return i;
            }
        }
        return -1;
    }

    private int branchCount(String sectionId) {
        int n = 0;
        for (int i = 0; i < host.store().branches.size(); i++) {
            if (sectionId.equals(host.store().branches.get(i).sectionId)) {
                n++;
            }
        }
        return n;
    }

    private void openMenu(View anchor, int rawX, int rawY, String id) {
        if (!sel.isSelected(id)) {
            sel.clear();
            sel.ensureSelected(id);
            adapter.notifyDataSetChanged();
        }
        List<ContextPopup.Action> acts = new ArrayList<ContextPopup.Action>();
        if (sel.count() == 1) {
            int idx = indexOfId(sel.getOrderedIds().get(0));
            if (ListOps.canMove(host.store().sections, idx, -1)) {
                acts.add(new ContextPopup.Action("up", "Выше", false));
            }
            if (ListOps.canMove(host.store().sections, idx, 1)) {
                acts.add(new ContextPopup.Action("down", "Ниже", false));
            }
            acts.add(new ContextPopup.Action("edit", "Править", false));
        }
        acts.add(new ContextPopup.Action("trash", "В корзину", true));
        if (sel.count() < host.store().sections.size()) {
            acts.add(new ContextPopup.Action("all", "Выбрать все", false));
        }
        acts.add(new ContextPopup.Action("clear", "Снять выбор", false));
        host.popup().show(anchor, rawX, rawY, acts, new ContextPopup.OnActionListener() {
            @Override
            public void onAction(String actionId) {
                if ("up".equals(actionId)) {
                    onMoveStep(-1);
                } else if ("down".equals(actionId)) {
                    onMoveStep(1);
                } else if ("edit".equals(actionId)) {
                    onEditSelected();
                } else if ("trash".equals(actionId)) {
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
    private class SectionAdapter extends BaseAdapter {
        @Override
        public int getCount() {
            return host.store().sections.size();
        }

        @Override
        public Object getItem(int position) {
            return host.store().sections.get(position);
        }

        @Override
        public long getItemId(int position) {
            return position;
        }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            final Section s = host.store().sections.get(position);
            LinearLayout card = new LinearLayout(ctx);
            card.setOrientation(LinearLayout.VERTICAL);
            int p = UiStyles.dp(ctx, 12);
            card.setPadding(p, p, p, p);
            UiStyles.styleCard(card, ctx, sel.isSelected(s.id));

            if (s.id.equals(editingId)) {
                editTitle = UiStyles.makeInput(ctx, "Название");
                editTitle.setText(s.title);
                editDesc = UiStyles.makeInput(ctx, "Описание");
                editDesc.setText(s.description);
                Limits.apply(editTitle, Limits.SECTION_TITLE);
                Limits.apply(editDesc, Limits.SECTION_DESC);
                card.addView(editTitle);
                LinearLayout.LayoutParams dp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                dp.topMargin = UiStyles.dp(ctx, 6);
                card.addView(editDesc, dp);
                LinearLayout bar = new LinearLayout(ctx);
                TextView ok = UiStyles.makeActionText(ctx, "Сохранить", 0xFFFF7A1A);
                ok.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        Motion.spring(v);
                        saveEdit();
                    }
                });
                TextView cancel = UiStyles.makeActionText(ctx, "Отмена", 0xFF8F96A3);
                cancel.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        Motion.spring(v);
                        editingId = null;
                        adapter.notifyDataSetChanged();
                    }
                });
                bar.addView(ok);
                bar.addView(cancel);
                card.addView(bar);
                return card;
            }

            LinearLayout top = new LinearLayout(ctx);
            top.setOrientation(LinearLayout.HORIZONTAL);
            TextView title = new TextView(ctx);
            title.setText(s.title);
            title.setTextColor(0xFFECEEF2);
            title.setTextSize(16f);
            top.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            TextView badge = new TextView(ctx);
            int sz = UiStyles.dp(ctx, 22);
            UiStyles.styleOrderBadge(badge, ctx, sel.orderOf(s.id));
            top.addView(badge, new LinearLayout.LayoutParams(sz, sz));
            card.addView(top);

            if (s.description != null && !s.description.isEmpty()) {
                TextView desc = new TextView(ctx);
                desc.setText(s.description);
                desc.setTextColor(0xFF8F96A3);
                desc.setTextSize(14f);
                card.addView(desc);
            }
            TextView meta = new TextView(ctx);
            meta.setText("Веток: " + branchCount(s.id));
            meta.setTextColor(0xFF8F96A3);
            meta.setTextSize(12f);
            card.addView(meta);

            ItemTouchTrigger.bind(card, new ItemTouchTrigger.Listener() {
                @Override
                public void onTap(View v) {
                    if (sel.isActive()) {
                        sel.toggle(s.id);
                        adapter.notifyDataSetChanged();
                    } else {
                        host.openSection(s.id);
                    }
                }

                @Override
                public void onContext(View v, int rawX, int rawY) {
                    openMenu(v, rawX, rawY, s.id);
                }
            });
            return card;
        }
    }
}
