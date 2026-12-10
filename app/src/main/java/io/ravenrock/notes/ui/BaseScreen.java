package io.ravenrock.notes.ui;

import android.net.Uri;

import java.util.List;

public abstract class BaseScreen implements Screen {
    @Override
    public void onSelectAll() {
    }

    @Override
    public void onCopy() {
    }

    @Override
    public void onMoveStep(int delta) {
    }

    @Override
    public void onEditSelected() {
    }

    @Override
    public void onTrashSelected() {
    }

    @Override
    public void onSubmitActiveForm() {
    }

    @Override
    public void onFilePicked(Uri uri) {
    }

    @Override
    public void onFilesPicked(List<Uri> uris) {
        if (uris != null) {
            for (int i = 0; i < uris.size(); i++) {
                onFilePicked(uris.get(i));
            }
        }
    }
}
