package io.ravenrock.notes.ui;

import java.util.List;

import io.ravenrock.notes.store.AttachmentStore;
import io.ravenrock.notes.store.ImageCache;
import io.ravenrock.notes.store.NoteStore;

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
    void pickFile();
    void copyText(String text);
    void exportArchive(String suggestedName, ArchiveCallback.ExportWriter writer);
    void importArchive(ArchiveCallback.ImportReader reader);
}
