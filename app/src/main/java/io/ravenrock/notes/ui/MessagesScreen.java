package io.ravenrock.notes.ui;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.net.Uri;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.PopupWindow;
import android.widget.ListView;
import android.widget.TextView;

import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import io.ravenrock.notes.store.Limits;

import io.ravenrock.notes.R;
import io.ravenrock.notes.model.Attachment;
import io.ravenrock.notes.model.Branch;
import io.ravenrock.notes.model.Section;
import io.ravenrock.notes.model.Message;
import io.ravenrock.notes.store.ArchiveImporter;
import io.ravenrock.notes.store.ArchiveStore;
import io.ravenrock.notes.store.AtomicFileIo;
import io.ravenrock.notes.store.BatchSender;
import io.ravenrock.notes.store.AudioPlayerService;
import io.ravenrock.notes.store.AudioQueue;
import io.ravenrock.notes.store.AudioTrack;
import io.ravenrock.notes.store.ListOps;
import io.ravenrock.notes.store.MessageOps;
import io.ravenrock.notes.store.Prefs;
import io.ravenrock.notes.store.TrashOps;
import io.ravenrock.notes.store.TrashRestore;

public class MessagesScreen extends BaseScreen implements AudioPlayerService.Listener {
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
    private PopupWindow movePopup;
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
        draftStrip = new LinearLayout(ctx);
        draftStrip.setOrientation(LinearLayout.VERTICAL);
        draftStrip.setBackgroundColor(0xFF0A0B0D);
        root.addView(draftStrip);
        LinearLayout barWrap = new LinearLayout(ctx);
        barWrap.setOrientation(LinearLayout.VERTICAL);
        barWrap.setBackgroundColor(0xFF000000);
        int wp = UiStyles.dp(ctx, 8);
        barWrap.setPadding(wp, wp, wp, wp);

        LinearLayout capsule = new LinearLayout(ctx);
        capsule.setOrientation(LinearLayout.HORIZONTAL);
        capsule.setGravity(Gravity.CENTER_VERTICAL);
        GradientDrawable capBg = new GradientDrawable();
        capBg.setColor(0xFF12141A);
        capBg.setStroke(Math.max(1, UiStyles.dp(ctx, 1)), 0xFF222630);
        capBg.setCornerRadius(UiStyles.dp(ctx, 26));
        capsule.setBackground(capBg);
        capsule.setPadding(UiStyles.dp(ctx, 4), UiStyles.dp(ctx, 4),
            UiStyles.dp(ctx, 6), UiStyles.dp(ctx, 4));

        ImageView attach = new ImageView(ctx);
        attach.setImageResource(R.drawable.ic_plus);
        attach.setScaleType(ImageView.ScaleType.CENTER);
        int sz = UiStyles.dp(ctx, 44);
        attach.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Motion.spring(v);
                pickForEdit = false;
                host.pickFile();
            }
        });
        capsule.addView(attach, new LinearLayout.LayoutParams(sz, sz));

        input = new EditText(ctx);
        input.setHint("Сообщение");
        input.setHintTextColor(0xFF8F96A3);
        input.setTextColor(0xFFECEEF2);
        input.setTextSize(15f);
        input.setBackground(null);
        input.setPadding(UiStyles.dp(ctx, 6), UiStyles.dp(ctx, 8),
            UiStyles.dp(ctx, 6), UiStyles.dp(ctx, 8));
        capsule.addView(input, new LinearLayout.LayoutParams(
            0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        ImageView send = new ImageView(ctx);
        send.setImageResource(R.drawable.ic_send);
        send.setScaleType(ImageView.ScaleType.CENTER);
        GradientDrawable sbg = new GradientDrawable();
        sbg.setShape(GradientDrawable.OVAL);
        sbg.setColor(0xFFFF7A1A);
        send.setBackground(sbg);
        int sendSz = UiStyles.dp(ctx, 40);
        send.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Motion.spring(v);
                sendMessage();
            }
        });
        capsule.addView(send, new LinearLayout.LayoutParams(sendSz, sendSz));
        barWrap.addView(capsule);
        root.addView(barWrap);
        AudioPlayerService.addListener(this);
        loadInitial(focusMessageId);
    }
    @Override
    public View getView() {
        return root;
    }

    @Override
    public void onAudioStateChanged() {
        adapter.notifyDataSetChanged();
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
        if (movePopup != null && movePopup.isShowing()) {
            movePopup.dismiss();
            return true;
        }
        if (editingId != null) {
            cancelEdit();
            return true;
        }
        if (sel.isActive()) {
            clearSelection();
            return true;
        }
        return false;
    }

    private void sendMessage() {
        String text = input.getText().toString();
        if (text.trim().isEmpty() && draftFiles.isEmpty()) {
            return;
        }
        long now = System.currentTimeMillis();
        List<Message> batch = BatchSender.buildMessages(text, draftFiles, now);
        if (batch.isEmpty()) {
            return;
        }
        messages.addAll(batch);
        if (saveAll()) {
            input.setText("");
            draftFiles.clear();
            renderDraftStrip();
            adapter.notifyDataSetChanged();
            listView.setSelection(messages.size() - 1);
        } else {
            messages.removeAll(batch);
        }
    }

    @Override
    public void onFilePicked(Uri uri) {
        if (uri == null) {
            return;
        }
        if (pickForEdit && editingId != null && currentAttachmentCount() >= Limits.MAX_ATTACHMENTS) {
            host.showError("Максимум " + Limits.MAX_ATTACHMENTS + " файлов при правке");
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
        DraftStrip.render(ctx, host, draftStrip, draftFiles, new DraftStrip.OnRemoveListener() {
            @Override
            public void onRemove(Attachment a) {
                draftFiles.remove(a);
                host.files().deleteIfUnused(a.id, TrashOps.collectReferencedAttachmentIds(host.store()));
                renderDraftStrip();
            }
        });
    }

    private boolean saveAll() {
        AudioPlayerService.bindStores(host.store(), host.files());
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
        refreshSelection();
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
            refreshSelection();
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
        clearSelection();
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

    private int currentAttachmentCount() {
        int idx = indexOfId(editingId);
        int count = editNewFiles.size();
        if (idx >= 0) {
            Message m = messages.get(idx);
            for (int i = 0; i < m.attachments.size(); i++) {
                if (!editDropIds.contains(m.attachments.get(i).id)) {
                    count++;
                }
            }
        }
        return count;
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
            clearSelection();
            saveAll();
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
        movePopup = BranchDropdown.show(ctx, input, host.store(), branchId,
            new BranchDropdown.OnPickListener() {
                @Override
                public void onPick(String targetBranchId) {
                    moveSelectedTo(targetBranchId);
                }
            });
    }

    private void moveSelectedTo(String targetBranchId) {
        try {
            List<Message> dst = host.store().loadBranch(targetBranchId);
            List<Message> moved = MessageOps.extract(messages, sel.getOrderedIds());
            dst.addAll(moved);
            host.store().saveBranch(targetBranchId, dst);
            clearSelection();
            saveAll();
        } catch (Exception e) {
            host.showError("Ошибка переноса: " + e.getMessage());
        }
    }

    public void onAttachmentUpdated() {
        saveAll();
        adapter.notifyDataSetChanged();
    }

    private void openAttachment(final Attachment target) {
        if (target.isText()) {
            host.openTextEditor(target);
            return;
        }
        if (target.isImage() && Prefs.useBuiltinImageViewer(ctx)) {
            openBuiltinGallery(target);
            return;
        }
        FileOpener.open(ctx, target, new FileOpener.ImageFallback() {
            @Override
            public void openImage(Attachment ignored) {
                openBuiltinGallery(target);
            }
        });
    }

    private void openBuiltinGallery(Attachment target) {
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

    private void clearSelection() {
        sel.clear();
        host.selectionBar().hide();
        adapter.notifyDataSetChanged();
    }

    private void openEmptyMenu(View anchor, int rawX, int rawY) {
        List<ContextPopup.Action> acts = new ArrayList<ContextPopup.Action>();
        acts.add(new ContextPopup.Action("import", "Импорт", false));
        host.popup().show(anchor, rawX, rawY, acts, new ContextPopup.OnActionListener() {
            @Override
            public void onAction(String actionId) {
                if ("import".equals(actionId)) {
                    host.importArchive(new ArchiveCallback.ImportReader() {
                        @Override
                        public void readFrom(InputStream in) throws Exception {
                            ArchiveImporter.importZip(host.store(), host.files(), in, sectionId, branchId);
                            new android.os.Handler(android.os.Looper.getMainLooper()).post(new Runnable() { @Override public void run() { loadInitial(null); } });
                        }
                    });
                }
            }
        });
    }

    private void exportSelected() {
        final List<Message> picked = MessageOps.pickInOrder(messages, sel.getOrderedIds());
        if (picked.isEmpty()) {
            return;
        }
        host.exportArchive("messages.rrnotes", new ArchiveCallback.ExportWriter() {
            @Override
            public void writeTo(OutputStream out) throws Exception {
                ArchiveStore.exportMessages(host.files(), picked, out);
            }
        });
    }

    private void exportSelectedNative() {
        final List<Message> picked = MessageOps.pickInOrder(messages, sel.getOrderedIds());
        if (picked.isEmpty()) {
            return;
        }
        host.exportArchive("messages-files.zip", new ArchiveCallback.ExportWriter() {
            @Override
            public void writeTo(OutputStream out) throws Exception {
                ArchiveStore.exportNative(host.files(), picked, out);
            }
        });
    }

    private void refreshSelection() {
        adapter.notifyDataSetChanged();
        if (!sel.isActive()) {
            host.selectionBar().hide();
            return;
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
        acts.add(new ContextPopup.Action("export", "Экспорт", false));
        acts.add(new ContextPopup.Action("export_as", "Экспортировать как", false));
        acts.add(new ContextPopup.Action("trash", "В корзину", true));
        if (sel.count() < messages.size()) {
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
                } else if ("copy".equals(actionId)) {
                    onCopy();
                } else if ("merge".equals(actionId)) {
                    mergeSelected();
                } else if ("move".equals(actionId)) {
                    showMovePicker();
                } else if ("export".equals(actionId)) {
                    exportSelected();
                } else if ("export_as".equals(actionId)) {
                    exportSelectedNative();
                } else if ("trash".equals(actionId)) {
                    onTrashSelected();
                } else if ("all".equals(actionId)) {
                    onSelectAll();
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
            if (m.id.equals(editingId)) {
                LinearLayout card = new LinearLayout(ctx);
                card.setOrientation(LinearLayout.VERTICAL);
                int p = UiStyles.dp(ctx, 12);
                card.setPadding(p, p, p, p);
                UiStyles.styleCard(card, ctx, false);
                buildEditCard(card, m);
                return card;
            }
            return MessageBubble.build(ctx, host, m, sel.orderOf(m.id),
                new MessageBubble.Callbacks() {
                    @Override
                    public boolean isSelectionActive() {
                        return sel.isActive();
                    }

                    @Override
                    public void onToggleSelect(String messageId) {
                        sel.toggle(messageId);
                        refreshSelection();
                    }

                    @Override
                    public void onContext(View v, int rawX, int rawY, String messageId) {
                        sel.toggle(messageId);
                        refreshSelection();
                    }

                    @Override
                    public void onOpenAttachment(Attachment a) {
                        openAttachment(a);
                    }

                    @Override
                    public void onPlayAudio(Attachment a) {
                        AudioTrack cur = AudioPlayerService.getCurrentTrack();
                        if (cur != null && cur.attachment.id.equals(a.id)) {
                            AudioPlayerService.toggle(ctx);
                            return;
                        }
                        AudioQueue.Built built = AudioQueue.buildFromBranch(
                            host.store(), host.files(), branchId, a.id);
                        AudioPlayerService.startQueue(ctx, host.store(), host.files(), branchId, built.tracks, built.startIndex);
                    }
                });
        }
    }

    private void buildEditCard(LinearLayout card, final Message m) {
        editInput = UiStyles.makeInput(ctx, "Текст сообщения");
        editInput.setText(m.text);
        card.addView(editInput);

        List<Attachment> active = new ArrayList<Attachment>();
        for (int i = 0; i < m.attachments.size(); i++) {
            Attachment a = m.attachments.get(i);
            if (!editDropIds.contains(a.id)) {
                active.add(a);
            }
        }
        active.addAll(editNewFiles);

        LinearLayout strip = new LinearLayout(ctx);
        strip.setOrientation(LinearLayout.VERTICAL);
        DraftStrip.render(ctx, host, strip, active, new DraftStrip.OnRemoveListener() {
            @Override
            public void onRemove(Attachment a) {
                if (editNewFiles.remove(a)) {
                    host.files().deleteIfUnused(a.id, TrashOps.collectReferencedAttachmentIds(host.store()));
                } else {
                    editDropIds.add(a.id);
                }
                adapter.notifyDataSetChanged();
            }
        });
        card.addView(strip);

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
