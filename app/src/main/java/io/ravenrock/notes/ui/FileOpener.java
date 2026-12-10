package io.ravenrock.notes.ui;

import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;

import io.ravenrock.notes.model.Attachment;
import io.ravenrock.notes.store.AttachmentProvider;

public final class FileOpener {
    public interface ImageFallback {
        void openImage(Attachment attachment);
    }

    private FileOpener() {
    }

    public static boolean open(Context ctx, Attachment a, ImageFallback fallback) {
        Uri uri = AttachmentProvider.buildUri(a.id, a.name, a.mime);
        String mime = (a.mime == null || a.mime.isEmpty()) ? "*/*" : a.mime;
        if (tryStart(ctx, uri, mime)) {
            return true;
        }
        if (a.isImage()) {
            if (tryStart(ctx, uri, "image/*")) {
                return true;
            }
            if (fallback != null) {
                fallback.openImage(a);
                return true;
            }
            return false;
        }
        return tryStart(ctx, uri, "*/*");
    }

    private static boolean tryStart(Context ctx, Uri uri, String mime) {
        Intent intent = new Intent(Intent.ACTION_VIEW);
        intent.setDataAndType(uri, mime);
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        try {
            ctx.startActivity(intent);
            return true;
        } catch (ActivityNotFoundException e) {
            return false;
        }
    }
}
