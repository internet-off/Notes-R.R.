package io.ravenrock.notes.ui;

import android.content.Context;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.PopupWindow;
import android.widget.TextView;

import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;

import io.ravenrock.notes.R;
import io.ravenrock.notes.model.Branch;
import io.ravenrock.notes.model.Section;
import io.ravenrock.notes.store.ArchiveImporter;
import io.ravenrock.notes.store.ArchiveStore;
import io.ravenrock.notes.store.AtomicFileIo;
import io.ravenrock.notes.store.Limits;
import io.ravenrock.notes.store.ListOps;
import io.ravenrock.notes.store.TrashOps;
import io.ravenrock.notes.store.TrashRestore;

public class BranchesScreen extends BaseScreen {
    private final Context ctx;
    private final AppHost host;
    private final String sectionId;
    private final SelectionTracker sel = new SelectionTracker();
    private final LinearLayout root;
    private PopupWindow movePopup;
    private PopupWindow createPopup;
    private final BaseAdapter adapter;
    private String editingId;
    private EditText editTitle;

    public BranchesScreen(Context ctx, AppHost host, String sectionId) {
        this.ctx = ctx;
        this.host = host;
        this.sectionId = sectionId;
        root = new LinearLayout(ctx);
        root.setOrientation(LinearLayout.VERTICAL);

        ListView list = UiStyles.makeListView(ctx, host.popup());
        adapter = new BranchAdapter();
        list.setAdapter(adapter);
        EmptySpaceTrigger.bind(list, new EmptySpaceTrigger.Listener() {
            @Override
            public void onEmptyContext(View v, int rawX, int rawY) {
                openEmptyMenu(v, rawX, rawY);
            }
        });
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
        if (movePopup != null && movePopup.isShowing()) {
            movePopup.dismiss();
            return true;
        }
        if (createPopup != null && createPopup.isShowing()) {
            createPopup.dismiss();
            return true;
        }
        if (editingId != null) {
            editingId = null;
            adapter.notifyDataSetChanged();
            return true;
        }
        if (sel.isActive()) {
            clearSelection();
            return true;
        }
        return false;
    }

    private List<Branch> visible() {
        return ListOps.branchesForSection(host.store().branches, sectionId);
    }

    private void openEmptyMenu(final View anchor, int rawX, int rawY) {
        List<ContextPopup.Action> acts = new ArrayList<ContextPopup.Action>();
        acts.add(new ContextPopup.Action("new", "Новая ветка", false));
        acts.add(new ContextPopup.Action("import", "Импорт", false));
        host.popup().show(anchor, rawX, rawY, acts, new ContextPopup.OnActionListener() {
            @Override
            public void onAction(String actionId) {
                if ("new".equals(actionId)) {
                    openCreatePopup(anchor);
                } else if ("import".equals(actionId)) {
                    host.importArchive(new ArchiveCallback.ImportReader() {
                        @Override
                        public void readFrom(InputStream in) throws Exception {
                            ArchiveImporter.importZip(host.store(), host.files(), in, sectionId, null);
                            new android.os.Handler(android.os.Looper.getMainLooper()).post(new Runnable() { @Override public void run() { adapter.notifyDataSetChanged(); } });
                        }
                    });
                }
            }
        });
    }

    private void openCreatePopup(View anchor) {
        createPopup = CreatePopup.show(ctx, anchor, "Новая ветка",
            Limits.BRANCH_TITLE, false, new CreatePopup.OnCreateListener() {
                @Override
                public void onCreate(String rawTitle, String ignored) {
                    String title = Limits.clamp(rawTitle, Limits.BRANCH_TITLE);
                    if (title.isEmpty()) {
                        return;
                    }
                    host.store().branches.add(
                        new Branch(AtomicFileIo.newId(), sectionId, title, false, 0));
                    if (saveIndex()) {
                        adapter.notifyDataSetChanged();
                    }
                }
            });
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
        List<Branch> list = visible();
        List<String> ids = new ArrayList<String>();
        for (int i = 0; i < list.size(); i++) {
            ids.add(list.get(i).id);
        }
        sel.selectAll(ids);
        refreshSelection();
    }

    @Override
    public void onMoveStep(int delta) {
        if (sel.count() != 1) {
            return;
        }
        Branch b = TrashRestore.findBranch(host.store(), sel.getOrderedIds().get(0));
        if (b != null && ListOps.moveBranch(host.store().branches, b, delta)) {
            saveIndex();
            refreshSelection();
        }
    }

    @Override
    public void onEditSelected() {
        if (sel.count() != 1) {
            return;
        }
        editingId = sel.getOrderedIds().get(0);
        clearSelection();
    }

    @Override
    public void onSubmitActiveForm() {
        if (editingId != null) {
            saveEdit();
        } else {
            openCreatePopup(root);
        }
    }
    private void saveEdit() {
        Branch b = TrashRestore.findBranch(host.store(), editingId);
        if (b == null || editTitle == null) {
            editingId = null;
            adapter.notifyDataSetChanged();
            return;
        }
        String t = Limits.clamp(editTitle.getText().toString(), Limits.BRANCH_TITLE);
        if (t.isEmpty()) {
            return;
        }
        b.title = t;
        editingId = null;
        saveIndex();
        adapter.notifyDataSetChanged();
    }

    @Override
    public void onTrashSelected() {
        if (!sel.isActive()) {
            return;
        }
        long now = System.currentTimeMillis();
        Section sec = TrashRestore.findSection(host.store(), sectionId);
        String secTitle = sec == null ? "" : sec.title;
        List<String> ids = sel.getOrderedIds();
        for (int i = 0; i < ids.size(); i++) {
            Branch b = TrashRestore.findBranch(host.store(), ids.get(i));
            if (b != null) {
                TrashOps.trashBranch(host.store(), b, secTitle, now);
            }
        }
        clearSelection();
        saveIndex();
    }

    private void showMovePicker() {
        final List<Section> targets = new ArrayList<Section>();
        List<String> labels = new ArrayList<String>();
        for (int i = 0; i < host.store().sections.size(); i++) {
            Section s = host.store().sections.get(i);
            if (!sectionId.equals(s.id)) {
                targets.add(s);
                labels.add(s.title);
            }
        }
        movePopup = RadioDropdown.show(ctx, root, labels, 0,
            new RadioDropdown.OnPickListener() {
                @Override
                public void onPick(int index) {
                    String dstId = targets.get(index).id;
                    List<String> ids = sel.getOrderedIds();
                    for (int j = 0; j < ids.size(); j++) {
                        Branch b = TrashRestore.findBranch(host.store(), ids.get(j));
                        if (b != null) {
                            ListOps.moveBranchToSection(host.store().branches, b, dstId);
                        }
                    }
                    clearSelection();
                    saveIndex();
                }
            });
    }

    private void togglePinSelected() {
        List<String> ids = sel.getOrderedIds();
        for (int i = 0; i < ids.size(); i++) {
            Branch b = TrashRestore.findBranch(host.store(), ids.get(i));
            if (b != null) {
                ListOps.togglePin(host.store().branches, b);
            }
        }
        clearSelection();
        saveIndex();
    }
    private void clearSelection() {
        sel.clear();
        host.selectionBar().hide();
        adapter.notifyDataSetChanged();
    }

    private void exportSelected() {
        final List<Branch> picked = new ArrayList<Branch>();
        List<String> ids = sel.getOrderedIds();
        for (int i = 0; i < ids.size(); i++) {
            Branch b = TrashRestore.findBranch(host.store(), ids.get(i));
            if (b != null) {
                picked.add(b);
            }
        }
        if (picked.isEmpty()) {
            return;
        }
        host.exportArchive("branches.rrnotes", new ArchiveCallback.ExportWriter() {
            @Override
            public void writeTo(OutputStream out) throws Exception {
                ArchiveStore.exportBranches(host.store(), host.files(), picked, out);
            }
        });
    }

    private void refreshSelection() {
        adapter.notifyDataSetChanged();
        if (!sel.isActive()) {
            host.selectionBar().hide();
            return;
        }
        List<Branch> vis = visible();
        List<ContextPopup.Action> acts = new ArrayList<ContextPopup.Action>();
        if (sel.count() == 1) {
            Branch b = TrashRestore.findBranch(host.store(), sel.getOrderedIds().get(0));
            if (b != null) {
                if (ListOps.canMoveBranch(host.store().branches, b, -1)) {
                    acts.add(new ContextPopup.Action("up", "Выше", false));
                }
                if (ListOps.canMoveBranch(host.store().branches, b, 1)) {
                    acts.add(new ContextPopup.Action("down", "Ниже", false));
                }
                acts.add(new ContextPopup.Action("edit", "Править", false));
                acts.add(new ContextPopup.Action("pin", b.pinned ? "Открепить" : "Закрепить", false));
            }
        } else {
            acts.add(new ContextPopup.Action("pin", "Закрепить / Открепить", false));
        }
        if (host.store().sections.size() > 1) {
            acts.add(new ContextPopup.Action("move", "Перенести", false));
        }
        acts.add(new ContextPopup.Action("export", "Экспорт", false));
        acts.add(new ContextPopup.Action("trash", "В корзину", true));
        if (sel.count() < vis.size()) {
            acts.add(new ContextPopup.Action("all", "Выбрать все", false));
        }
        host.selectionBar().show(sel.count(), acts, new Runnable() {
            @Override
            public void run() {
                clearSelection();
            }
        }, new ContextPopup.OnActionListener() {
            @Override
            public void onAction(String actionId) {
                if ("up".equals(actionId)) {
                    onMoveStep(-1);
                } else if ("down".equals(actionId)) {
                    onMoveStep(1);
                } else if ("edit".equals(actionId)) {
                    onEditSelected();
                } else if ("pin".equals(actionId)) {
                    togglePinSelected();
                } else if ("move".equals(actionId)) {
                    showMovePicker();
                } else if ("export".equals(actionId)) {
                    exportSelected();
                } else if ("trash".equals(actionId)) {
                    onTrashSelected();
                } else if ("all".equals(actionId)) {
                    onSelectAll();
                }
            }
        });
    }

    private class BranchAdapter extends BaseAdapter {
        @Override
        public int getCount() {
            return visible().size();
        }

        @Override
        public Object getItem(int position) {
            return visible().get(position);
        }

        @Override
        public long getItemId(int position) {
            return position;
        }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            final Branch b = visible().get(position);
            LinearLayout card = new LinearLayout(ctx);
            card.setOrientation(LinearLayout.VERTICAL);
            int p = UiStyles.dp(ctx, 12);
            card.setPadding(p, p, p, p);
            UiStyles.styleCard(card, ctx, sel.isSelected(b.id));
            if (b.id.equals(editingId)) {
                editTitle = UiStyles.makeInput(ctx, "Название ветки");
                editTitle.setText(b.title);
                Limits.apply(editTitle, Limits.BRANCH_TITLE);
                card.addView(editTitle);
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
            if (b.pinned) {
                ImageView pin = new ImageView(ctx);
                pin.setImageResource(R.drawable.ic_pin);
                int ps = UiStyles.dp(ctx, 18);
                top.addView(pin, new LinearLayout.LayoutParams(ps, ps));
            }
            TextView title = new TextView(ctx);
            title.setText(b.title);
            title.setTextColor(0xFFECEEF2);
            title.setTextSize(16f);
            top.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            TextView badge = new TextView(ctx);
            int sz = UiStyles.dp(ctx, 22);
            UiStyles.styleOrderBadge(badge, ctx, sel.orderOf(b.id));
            top.addView(badge, new LinearLayout.LayoutParams(sz, sz));
            card.addView(top);
            TextView meta = new TextView(ctx);
            meta.setText("Сообщений: " + b.messageCount);
            meta.setTextColor(0xFF8F96A3);
            meta.setTextSize(12f);
            card.addView(meta);
            ItemTouchTrigger.bind(card, new ItemTouchTrigger.Listener() {
                @Override
                public void onTap(View v) {
                    if (sel.isActive()) {
                        sel.toggle(b.id);
                        refreshSelection();
                    } else {
                        host.openBranch(sectionId, b.id, null);
                    }
                }

                @Override
                public void onContext(View v, int rawX, int rawY) {
                    sel.toggle(b.id);
                    refreshSelection();
                }
            });
            return card;
        }
    }
}
