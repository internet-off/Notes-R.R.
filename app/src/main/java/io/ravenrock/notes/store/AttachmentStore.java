package io.ravenrock.notes.store;

import android.content.ContentResolver;
import android.database.Cursor;
import android.net.Uri;
import android.provider.OpenableColumns;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Set;

import io.ravenrock.notes.model.Attachment;

public class AttachmentStore {
    private final File dir;

    public AttachmentStore(File rootDir) {
        this.dir = new File(rootDir, "attachments");
    }

    public File fileFor(String id) {
        return new File(dir, id);
    }

    public Attachment importUri(ContentResolver cr, Uri uri) throws IOException {
        if (!dir.exists() && !dir.mkdirs()) {
            throw new IOException("Cannot create attachments dir");
        }
        String id = AtomicFileIo.newId();
        String name = queryDisplayName(cr, uri);
        if (name == null || name.trim().isEmpty()) {
            name = "file_" + id;
        }
        String mime = cr.getType(uri);
        if (mime == null || mime.trim().isEmpty()) {
            mime = "application/octet-stream";
        }
        File tmp = new File(dir, id + ".tmp");
        File dst = fileFor(id);
        long total = copyWithLimit(cr, uri, tmp);
        if (!tmp.renameTo(dst)) {
            tmp.delete();
            throw new IOException("Cannot save attachment");
        }
        return new Attachment(id, name, mime, total);
    }

    private long copyWithLimit(ContentResolver cr, Uri uri, File tmp) throws IOException {
        InputStream in = cr.openInputStream(uri);
        if (in == null) {
            throw new IOException("Cannot open file");
        }
        FileOutputStream out = new FileOutputStream(tmp);
        long total = 0L;
        boolean ok = false;
        try {
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) != -1) {
                total += n;
                out.write(buf, 0, n);
            }
            out.flush();
            out.getFD().sync();
            ok = true;
            return total;
        } finally {
            try {
                in.close();
            } catch (IOException ignored) {
            }
            try {
                out.close();
            } catch (IOException ignored) {
            }
            if (!ok && tmp.exists()) {
                tmp.delete();
            }
        }
    }

    private String queryDisplayName(ContentResolver cr, Uri uri) {
        Cursor c = cr.query(uri, new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null);
        if (c == null) {
            return null;
        }
        try {
            if (c.moveToFirst()) {
                int idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                if (idx >= 0) {
                    return c.getString(idx);
                }
            }
            return null;
        } finally {
            c.close();
        }
    }

    public void deleteIfUnused(String id, Set<String> referencedIds) {
        if (referencedIds != null && referencedIds.contains(id)) {
            return;
        }
        File f = fileFor(id);
        if (f.exists()) {
            f.delete();
        }
    }

    public void sweepOrphans(Set<String> referencedIds) {
        if (!dir.exists()) return;
        File[] all = dir.listFiles();
        if (all == null) return;
        for (int i = 0; i < all.length; i++) {
            File f = all[i];
            if (!f.isFile()) continue;
            String name = f.getName();
            if (name.endsWith(".tmp")) {
                f.delete();
                continue;
            }
            if (referencedIds == null || !referencedIds.contains(name)) {
                f.delete();
            }
        }
    }
}
