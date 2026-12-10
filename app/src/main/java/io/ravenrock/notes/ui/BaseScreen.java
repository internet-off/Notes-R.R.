package io.ravenrock.notes.ui;

import android.net.Uri;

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
}
