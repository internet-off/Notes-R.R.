package io.ravenrock.notes.store;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;

import java.io.File;
import java.io.FileNotFoundException;

public class AttachmentProvider extends ContentProvider {
    public static final String AUTHORITY = "io.ravenrock.notes.files";

    public static Uri buildUri(String id, String name, String mime) {
        return new Uri.Builder()
            .scheme("content")
            .authority(AUTHORITY)
            .appendPath(id)
            .appendQueryParameter("name", name == null ? id : name)
            .appendQueryParameter("mime", mime == null ? "application/octet-stream" : mime)
            .build();
    }

    @Override
    public boolean onCreate() {
        return true;
    }

    @Override
    public ParcelFileDescriptor openFile(Uri uri, String mode) throws FileNotFoundException {
        if (getContext() == null || uri == null) {
            throw new FileNotFoundException("No context");
        }
        String id = uri.getLastPathSegment();
        if (id == null || id.indexOf('/') >= 0 || id.indexOf('.') >= 0) {
            throw new FileNotFoundException("Invalid id");
        }
        File file = new AttachmentStore(getContext().getFilesDir()).fileFor(id);
        if (!file.exists()) {
            throw new FileNotFoundException(id);
        }
        return ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY);
    }

    @Override
    public Cursor query(Uri uri, String[] proj, String sel, String[] args, String sort) {
        String id = uri.getLastPathSegment();
        String name = uri.getQueryParameter("name");
        File file = getContext() == null || id == null
            ? null : new AttachmentStore(getContext().getFilesDir()).fileFor(id);
        long size = file != null && file.exists() ? file.length() : 0L;
        MatrixCursor c = new MatrixCursor(new String[]{
            OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE
        });
        c.addRow(new Object[]{name == null ? id : name, Long.valueOf(size)});
        return c;
    }

    @Override
    public String getType(Uri uri) {
        String mime = uri.getQueryParameter("mime");
        return mime == null || mime.isEmpty() ? "application/octet-stream" : mime;
    }

    @Override
    public Uri insert(Uri uri, ContentValues values) {
        return null;
    }

    @Override
    public int delete(Uri uri, String selection, String[] selectionArgs) {
        return 0;
    }

    @Override
    public int update(Uri uri, ContentValues values, String selection, String[] selectionArgs) {
        return 0;
    }
}
