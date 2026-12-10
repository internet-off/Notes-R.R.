package io.ravenrock.notes.store;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.Charset;
import java.util.UUID;

public final class AtomicFileIo {
    private static final Charset UTF8 = Charset.forName("UTF-8");

    private AtomicFileIo() {
    }

    public static String newId() {
        return UUID.randomUUID().toString().replace("-", "").substring(0, 16);
    }

    public static String readUtf8(File file) throws IOException {
        FileInputStream in = new FileInputStream(file);
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            int n;
            while ((n = in.read(buf)) != -1) {
                out.write(buf, 0, n);
            }
            return new String(out.toByteArray(), UTF8);
        } finally {
            try {
                in.close();
            } catch (IOException ignored) {
            }
        }
    }

    public static void writeUtf8Atomic(File target, String content) throws IOException {
        File parent = target.getParentFile();
        if (parent != null && !parent.exists() && !parent.mkdirs()) {
            throw new IOException("Cannot create dir: " + parent.getAbsolutePath());
        }
        File tmp = new File(parent, target.getName() + ".tmp");
        FileOutputStream out = new FileOutputStream(tmp);
        boolean ok = false;
        try {
            byte[] data = content.getBytes(UTF8);
            out.write(data);
            out.flush();
            out.getFD().sync();
            ok = true;
        } finally {
            try {
                out.close();
            } catch (IOException ignored) {
            }
            if (!ok && tmp.exists()) {
                tmp.delete();
            }
        }
        if (target.exists() && !target.delete()) {
            if (!tmp.renameTo(target)) {
                tmp.delete();
                throw new IOException("Cannot replace file: " + target.getName());
            }
            return;
        }
        if (!tmp.renameTo(target)) {
            tmp.delete();
            throw new IOException("Cannot rename tmp to: " + target.getName());
        }
    }
}
