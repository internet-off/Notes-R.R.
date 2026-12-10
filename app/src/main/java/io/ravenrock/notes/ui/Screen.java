package io.ravenrock.notes.ui;

import android.net.Uri;
import android.view.View;

import java.util.List;

public interface Screen {
    View getView();
    boolean onEscapeOrBack();
    void onSelectAll();
    void onCopy();
    void onMoveStep(int delta);
    void onEditSelected();
    void onTrashSelected();
    void onSubmitActiveForm();
    void onFilePicked(Uri uri);
    void onFilesPicked(List<Uri> uris);
}
