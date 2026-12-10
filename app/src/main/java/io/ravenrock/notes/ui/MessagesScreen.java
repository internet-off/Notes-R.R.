package io.ravenrock.notes.ui;

import android.content.Context;
import android.graphics.Bitmap;
import android.net.Uri;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import io.ravenrock.notes.R;
import io.ravenrock.notes.model.Attachment;
import io.ravenrock.notes.model.Branch;
import io.ravenrock.notes.model.Message;
import io.ravenrock.notes.model.Section;
import io.ravenrock.notes.store.AtomicFileIo;
import io.ravenrock.notes.store.ListOps;
import io.ravenrock.notes.store.MessageOps;
import io.ravenrock.notes.store.TrashOps;
import io.ravenrock.notes.store.TrashRestore;

public class MessagesScreen extends BaseScreen {
    private final Context ctx;
    private final AppHost host;
    private final String sectionId;
    private final String branchId;
    private final SelectionTracker sel = new SelectionTracker();
    private final List<Message> messages = new ArrayList<Message>();
    private final List<Attachment> draftFiles = new ArrayList<Attachment>();
    private final List<Attachment> editNewFiles = new ArrayList<Attachment>();
    private final Set<String> editDropIds = new HashSet<String>();
    private final LinearLayout root;
    private final ListView listView;
    private final LinearLayout moveBar;
    private final LinearLayout draftStrip;
    private final EditText input;
    private final BaseAdapter adapter;
    private String editingId;
    private EditText editInput;
    private boolean pickForEdit;

    public MessagesScreen(Context ctx, AppHost host, String sectionId,
            String branchId, String focusMessageId) {
        this.ctx = ctx;
        this.host = host;
        this.sectionId = sectionId;
        this.branchId = branchId;
        root = new LinearLayout(ctx);
        root.setOrientation(LinearLayout.VERTICAL);
        listView = UiStyles.makeListView(ctx, host.popup());
        adapter = new MessageAdapter();
        listView.setAdapter(adapter);
        root.addView(listView, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        moveBar = new LinearLayout(ctx);
        moveBar.setOrientation(LinearLayout.VERTICAL);
        moveBar.setBackgroundColor(0xFF1B1F27);
        int mp = UiStyles.dp(ctx, 8);
        moveBar.setPadding(mp, mp, mp, mp);
        moveBar.setVisibility(View.GONE);
        root.addView(moveBar);
        draftStrip = new LinearLayout(ctx);
        draftStrip.setOrientation(LinearLayout.VERTICAL);
        draftStrip.setBackgroundColor(0xFF14161A);
        root.addView(draftStrip);
        View div = new View(ctx);
        div.setBackgroundColor(0xFF272B33);
        root.addView(div, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, UiStyles.dp(ctx, 1))));
        LinearLayout bar = new LinearLayout(ctx);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setBackgroundColor(0xFF14161A);
        int p = UiStyles.dp(ctx, 6);
        bar.setPadding(p, p, p, p);
        ImageView attach = new ImageView(ctx);
        attach.setImageResource(R.drawable.ic_attach);
        attach.setScaleType(ImageView.ScaleType.CENTER);
        int sz = UiStyles.dp(ctx, 48);
        attach.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Motion.spring(v);
                pickForEdit = false;
                host.pickFile();
            }
        });
        bar.addView(attach, new LinearLayout.LayoutParams(sz, sz));
        input = UiStyles.makeInput(ctx, "Сообщение");
        bar.addView(input, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView send = UiStyles.makeActionText(ctx, "Отправить", 0xFFFF7A1A);
        send.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Motion.spring(v);
                sendMessage();
            }
        });
        bar.addView(send);
        root.addView(bar);
        loadInitial(focusMessageId);
    }
    @Override
    public View getView() {
        return root;
    }

    public void jumpToMessage(String messageId) {
        int idx = indexOfId(messageId);
        if (idx >= 0) {
            listView.setSelection(idx);
        }
    }

    private void loadInitial(String focusMessageId) {
        try {
            messages.clear();
            messages.addAll(host.store().loadBranch(branchId));
            adapter.notifyDataSetChanged();
            if (focusMessageId != null && !focusMessageId.isEmpty()) {
                jumpToMessage(focusMessageId);
            } else if (!messages.isEmpty()) {
                listView.setSelection(messages.size() - 1);
            }
        } catch (Exception e) {
            host.showError("Ошибка чтения ветки: " + e.getMessage());
        }
    }

    @Override
    public boolean onEscapeOrBack() {
        if (host.popup().isShowing()) {
            host.popup().dismiss();
            return true;
        }
        if (moveBar.getVisibility() == View.VISIBLE) {
            moveBar.setVisibility(View.GONE);
            return true;
        }
        if (editingId != null) {
            cancelEdit();
            return true;
        }
        if (sel.isActive()) {
            sel.clear();
            adapter.notifyDataSetChanged();
            return true;
        }
        return false;
    }

    private void sendMessage() {
        String text = input.getText().toString().trim();
        if (text.isEmpty() && draftFiles.isEmpty()) {
            return;
        }
        long now = System.currentTimeMillis();
        List<Attachment> files = new ArrayList<Attachment>(draftFiles);
        Message msg = new Message(AtomicFileIo.newId(), text, now, now, files);
        messages.add(msg);
        if (saveAll()) {
            input.setText("");
            draftFiles.clear();
            renderDraftStrip();
            adapter.notifyDataSetChanged();
            listView.setSelection(messages.size() - 1);
        } else {
            messages.remove(msg);
        }
    }

    @Override
    public void onFilePicked(Uri uri) {
        if (uri == null) {
            return;
        }
        try {
            Attachment a = host.files().importUri(ctx.getContentResolver(), uri);
            if (pickForEdit && editingId != null) {
                editNewFiles.add(a);
                adapter.notifyDataSetChanged();
            } else {
                draftFiles.add(a);
                renderDraftStrip();
            }
        } catch (Exception e) {
            host.showError("Файл не добавлен: " + e.getMessage());
        }
    }

    private void renderDraftStrip() {
        draftStrip.removeAllViews();
        int pad = UiStyles.dp(ctx, 8);
        for (int i = 0; i < draftFiles.size(); i++) {
            final Attachment a = draftFiles.get(i);
            TextView row = UiStyles.makeActionText(ctx, "Убрать: " + a.name, 0xFF8F96A3);
            row.setPadding(pad, 0, pad, 0);
            row.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    Motion.spring(v);
                    draftFiles.remove(a);
                    host.files().deleteIfUnused(a.id, TrashOps.collectReferencedAttachmentIds(host.store()));
                    renderDraftStrip();
                }
            });
            draftStrip.addView(row);
        }
    }

    private boolean saveAll() {
        try {
            host.store().saveBranch(branchId, messages);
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
        for (int i = 0; i < messages.size(); i++) {
            ids.add(messages.get(i).id);
        }
        sel.selectAll(ids);
        adapter.notifyDataSetChanged();
    }

    @Override
    public void onCopy() {
        String joined = MessageOps.joinTexts(MessageOps.pickInOrder(messages, sel.getOrderedIds()));
        if (!joined.isEmpty()) {
            host.copyText(joined);
        }
    }

    @Override
    public void onMoveStep(int delta) {
        if (sel.count() != 1) {
            return;
        }
        int idx = indexOfId(sel.getOrderedIds().get(0));
        if (ListOps.move(messages, idx, delta)) {
            saveAll();
            adapter.notifyDataSetChanged();
        }
    }

    @Override
    public void onEditSelected() {
        if (sel.count() != 1) {
            return;
        }
        editingId = sel.getOrderedIds().get(0);
        editNewFiles.clear();
        editDropIds.clear();
        sel.clear();
        adapter.notifyDataSetChanged();
    }

    @Override
    public void onSubmitActiveForm() {
        if (editingId != null) {
            saveEdit();
        } else {
            sendMessage();
        }
    }

    private void cancelEdit() {
        for (int i = 0; i < editNewFiles.size(); i++) {
            host.files().deleteIfUnused(editNewFiles.get(i).id,
                TrashOps.collectReferencedAttachmentIds(host.store()));
        }
        editNewFiles.clear();
        editDropIds.clear();
        editingId = null;
        adapter.notifyDataSetChanged();
    }

    private void saveEdit() {
        int idx = indexOfId(editingId);
        if (idx < 0 || editInput == null) {
            cancelEdit();
            return;
        }
        Message m = messages.get(idx);
        String nextText = editInput.getText().toString().trim();
        List<Attachment> kept = new ArrayList<Attachment>();
        for (int i = 0; i < m.attachments.size(); i++) {
            Attachment a = m.attachments.get(i);
            if (!editDropIds.contains(a.id)) {
                kept.add(a);
            }
        }
        kept.addAll(editNewFiles);
        if (nextText.isEmpty() && kept.isEmpty()) {
            return;
        }
        m.text = nextText;
        m.attachments = kept;
        m.updatedAt = System.currentTimeMillis();
        editNewFiles.clear();
        editDropIds.clear();
        editingId = null;
        saveAll();
        adapter.notifyDataSetChanged();
    }

    private void mergeSelected() {
        if (MessageOps.merge(messages, sel.getOrderedIds(), System.currentTimeMillis())) {
            sel.clear();
            saveAll();
            adapter.notifyDataSetChanged();
        }
    }

    @Override
    public void onTrashSelected() {
        if (!sel.isActive()) {
            return;
        }
        long now = System.currentTimeMillis();
        String path = originPath();
        List<String> ids = sel.getOrderedIds();
        for (int i = 0; i < ids.size(); i++) {
            int idx = indexOfId(ids.get(i));
            if (idx >= 0) {
                Message m = messages.remove(idx);
                TrashOps.trashMessage(host.store(), m, idx, sectionId, branchId, path, now);
            }
        }
        sel.clear();
        saveAll();
        adapter.notifyDataSetChanged();
    }
    private String originPath() {
        Section s = TrashRestore.findSection(host.store(), sectionId);
        Branch b = TrashRestore.findBranch(host.store(), branchId);
        String st = s == null ? "Раздел" : s.title;
        String bt = b == null ? "Ветка" : b.title;
        return st + " / " + bt;
    }

    private int indexOfId(String id) {
        for (int i = 0; i < messages.size(); i++) {
            if (messages.get(i).id.equals(id)) {
                return i;
            }
        }
        return -1;
    }

    private void showMovePicker() {
        moveBar.removeAllViews();
        for (int i = 0; i < host.store().branches.size(); i++) {
            final Branch b = host.store().branches.get(i);
            if (branchId.equals(b.id)) {
                continue;
            }
            Section s = TrashRestore.findSection(host.store(), b.sectionId);
            String label = "В: " + (s == null ? "" : s.title + " / ") + b.title;
            TextView pick = UiStyles.makeActionText(ctx, label, 0xFFECEEF2);
            pick.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    Motion.spring(v);
                    moveSelectedTo(b.id);
                }
            });
            moveBar.addView(pick);
        }
        TextView cancel = UiStyles.makeActionText(ctx, "Отмена", 0xFF8F96A3);
        cancel.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Motion.spring(v);
                moveBar.setVisibility(View.GONE);
            }
        });
        moveBar.addView(cancel);
        moveBar.setVisibility(View.VISIBLE);
    }

    private void moveSelectedTo(String targetBranchId) {
        try {
            List<Message> dst = host.store().loadBranch(targetBranchId);
            List<Message> moved = MessageOps.extract(messages, sel.getOrderedIds());
            dst.addAll(moved);
            host.store().saveBranch(targetBranchId, dst);
            sel.clear();
            moveBar.setVisibility(View.GONE);
            saveAll();
            adapter.notifyDataSetChanged();
        } catch (Exception e) {
            host.showError("Ошибка переноса: " + e.getMessage());
        }
    }

    private void openAttachment(final Attachment target) {
        FileOpener.open(ctx, target, new FileOpener.ImageFallback() {
            @Override
            public void openImage(Attachment ignored) {
                List<BranchImage> gallery = new ArrayList<BranchImage>();
                int start = 0;
                for (int i = 0; i < messages.size(); i++) {
                    Message m = messages.get(i);
                    if (m.attachments == null) {
                        continue;
                    }
                    for (int j = 0; j < m.attachments.size(); j++) {
                        Attachment a = m.attachments.get(j);
                        if (a != null && a.isImage()) {
                            if (a.id.equals(target.id)) {
                                start = gallery.size();
                            }
                            gallery.add(new BranchImage(a, m.id, i + 1));
                        }
                    }
                }
                host.openImageOverlay(gallery, start);
            }
        });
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
            if (ListOps.canMove(messages, idx, -1)) {
                acts.add(new ContextPopup.Action("up", "Выше", false));
            }
            if (ListOps.canMove(messages, idx, 1)) {
                acts.add(new ContextPopup.Action("down", "Ниже", false));
            }
            acts.add(new ContextPopup.Action("edit", "Править", false));
        }
        String joined = MessageOps.joinTexts(MessageOps.pickInOrder(messages, sel.getOrderedIds()));
        if (!joined.isEmpty()) {
            acts.add(new ContextPopup.Action("copy", "Копировать", false));
        }
        if (sel.count() >= 2) {
            acts.add(new ContextPopup.Action("merge", "Объединить", false));
        }
        if (host.store().branches.size() > 1) {
            acts.add(new ContextPopup.Action("move", "Перенести", false));
        }
        acts.add(new ContextPopup.Action("trash", "В корзину", true));
        if (sel.count() < messages.size()) {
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
                } else if ("copy".equals(actionId)) {
                    onCopy();
                } else if ("merge".equals(actionId)) {
                    mergeSelected();
                } else if ("move".equals(actionId)) {
                    showMovePicker();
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
    private class MessageAdapter extends BaseAdapter {
        @Override
        public int getCount() {
            return messages.size();
        }

        @Override
        public Object getItem(int position) {
            return messages.get(position);
        }

        @Override
        public long getItemId(int position) {
            return position;
        }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            final Message m = messages.get(position);
            LinearLayout card = new LinearLayout(ctx);
            card.setOrientation(LinearLayout.VERTICAL);
            int p = UiStyles.dp(ctx, 12);
            card.setPadding(p, p, p, p);
            UiStyles.styleCard(card, ctx, sel.isSelected(m.id));
            if (m.id.equals(editingId)) {
                buildEditCard(card, m);
                return card;
            }
            LinearLayout top = new LinearLayout(ctx);
            top.setOrientation(LinearLayout.HORIZONTAL);
            TextView time = new TextView(ctx);
            time.setText(TimeFormat.formatMessage(m.createdAt, m.updatedAt));
            time.setTextColor(0xFF8F96A3);
            time.setTextSize(12f);
            top.addView(time, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            TextView badge = new TextView(ctx);
            int sz = UiStyles.dp(ctx, 22);
            UiStyles.styleOrderBadge(badge, ctx, sel.orderOf(m.id));
            top.addView(badge, new LinearLayout.LayoutParams(sz, sz));
            card.addView(top);
            if (m.text != null && !m.text.isEmpty()) {
                TextView body = new TextView(ctx);
                body.setText(LinkHighlighter.format(m.text));
                body.setTextColor(0xFFECEEF2);
                body.setTextSize(15f);
                card.addView(body);
            }
            for (int i = 0; i < m.attachments.size(); i++) {
                final Attachment a = m.attachments.get(i);
                if (a.isImage()) {
                    Bitmap bmp = host.images().getThumb(a.id, host.files().fileFor(a.id));
                    if (bmp != null) {
                        ImageView iv = new ImageView(ctx);
                        iv.setImageBitmap(bmp);
                        iv.setScaleType(ImageView.ScaleType.FIT_START);
                        iv.setOnClickListener(new View.OnClickListener() {
                            @Override
                            public void onClick(View v) {
                                openAttachment(a);
                            }
                        });
                        card.addView(iv);
                    }
                }
                TextView fileRow = UiStyles.makeActionText(ctx, a.name, 0xFFFF7A1A);
                fileRow.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        Motion.spring(v);
                        openAttachment(a);
                    }
                });
                card.addView(fileRow);
            }
            ItemTouchTrigger.bind(card, new ItemTouchTrigger.Listener() {
                @Override
                public void onTap(View v) {
                    if (sel.isActive()) {
                        sel.toggle(m.id);
                        adapter.notifyDataSetChanged();
                    }
                }

                @Override
                public void onContext(View v, int rawX, int rawY) {
                    openMenu(v, rawX, rawY, m.id);
                }
            });
            return card;
        }
    }
    private void buildEditCard(LinearLayout card, Message m) {
        editInput = UiStyles.makeInput(ctx, "Текст сообщения");
        editInput.setText(m.text);
        card.addView(editInput);
        for (int i = 0; i < m.attachments.size(); i++) {
            final Attachment a = m.attachments.get(i);
            final boolean dropped = editDropIds.contains(a.id);
            String label = (dropped ? "Вернуть: " : "Убрать: ") + a.name;
            TextView row = UiStyles.makeActionText(ctx, label, dropped ? 0xFFFF7A1A : 0xFFFF5C5C);
            row.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    Motion.spring(v);
                    if (dropped) {
                        editDropIds.remove(a.id);
                    } else {
                        editDropIds.add(a.id);
                    }
                    adapter.notifyDataSetChanged();
                }
            });
            card.addView(row);
        }
        for (int i = 0; i < editNewFiles.size(); i++) {
            final Attachment a = editNewFiles.get(i);
            TextView row = UiStyles.makeActionText(ctx, "Убрать новый: " + a.name, 0xFF8F96A3);
            row.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    Motion.spring(v);
                    editNewFiles.remove(a);
                    host.files().deleteIfUnused(a.id, TrashOps.collectReferencedAttachmentIds(host.store()));
                    adapter.notifyDataSetChanged();
                }
            });
            card.addView(row);
        }
        LinearLayout bar = new LinearLayout(ctx);
        TextView addFile = UiStyles.makeActionText(ctx, "Файл", 0xFFECEEF2);
        addFile.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Motion.spring(v);
                pickForEdit = true;
                host.pickFile();
            }
        });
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
                cancelEdit();
            }
        });
        bar.addView(addFile);
        bar.addView(ok);
        bar.addView(cancel);
        card.addView(bar);
    }
}
