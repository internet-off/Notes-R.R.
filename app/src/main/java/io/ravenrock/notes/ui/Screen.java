package io.ravenrock.notes.ui;

import android.net.Uri;
import android.view.View;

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
}
