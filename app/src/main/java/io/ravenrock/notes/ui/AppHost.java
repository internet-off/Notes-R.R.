package io.ravenrock.notes.ui;

import java.util.List;

import io.ravenrock.notes.store.AttachmentStore;
import io.ravenrock.notes.store.ImageCache;
import io.ravenrock.notes.store.NoteStore;
import io.ravenrock.notes.store.SearchEngine;

public interface AppHost {
    NoteStore store();
    AttachmentStore files();
    ImageCache images();
    ContextPopup popup();
    SelectionBar selectionBar();
    void showError(String msg);
    void refreshTrashCount();
    void openTrash();
    void openSection(String sectionId);
    void openBranch(String sectionId, String branchId, String focusMessageId);
    void openImageOverlay(List<BranchImage> images, int startIndex);
    void openViewerOverlay(List<SearchEngine.Hit> hits, int startIndex);
    void openTextEditor(io.ravenrock.notes.model.Attachment attachment);
    void pickFile();
    void copyText(String text);
    void exportArchive(String suggestedName, ArchiveCallback.ExportWriter writer);
    void importArchive(ArchiveCallback.ImportReader reader);
}
