package io.ravenrock.notes.store;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.charset.Charset;

public final class PagedTextFile {
    public static final int PAGE_BYTES = 16384;
    private static final Charset UTF8 = Charset.forName("UTF-8");

    public static final class Page {
        public final int index;
        public final int totalPages;
        public final long startByte;
        public final long endByte;
        public final String text;

        public Page(int index, int totalPages, long startByte, long endByte, String text) {
            this.index = index;
            this.totalPages = totalPages;
            this.startByte = startByte;
            this.endByte = endByte;
            this.text = text;
        }
    }

    private PagedTextFile() {
    }

    public static int pageCount(File file) {
        long len = file != null && file.exists() ? file.length() : 0L;
        return Math.max(1, (int) ((len + PAGE_BYTES - 1L) / PAGE_BYTES));
    }

    public static Page readPage(File file, int pageIndex) throws IOException {
        int total = pageCount(file);
        int idx = Math.max(0, Math.min(pageIndex, total - 1));
        long len = file.exists() ? file.length() : 0L;
        if (len == 0L) {
            return new Page(0, 1, 0L, 0L, "");
        }
        long start = alignUtf8(file, (long) idx * PAGE_BYTES);
        long rawEnd = Math.min(len, (long) (idx + 1) * PAGE_BYTES);
        long end = rawEnd < len ? alignUtf8(file, rawEnd) : len;
        if (end < start) end = start;
        int count = (int) (end - start);
        byte[] buf = new byte[count];
        RandomAccessFile raf = new RandomAccessFile(file, "r");
        try {
            raf.seek(start);
            raf.readFully(buf);
        } finally {
            raf.close();
        }
        return new Page(idx, total, start, end, new String(buf, UTF8));
    }

    public static void replaceRange(File file, long startByte, long endByte, String newText) throws IOException {
        File tmp = new File(file.getParentFile(), file.getName() + ".tmp");
        FileInputStream in = new FileInputStream(file);
        FileOutputStream out = new FileOutputStream(tmp);
        try {
            copyBytes(in, out, startByte);
            long skip = endByte - startByte;
            while (skip > 0) {
                long s = in.skip(skip);
                if (s <= 0) break;
                skip -= s;
            }
            out.write(newText.getBytes(UTF8));
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) {
                out.write(buf, 0, n);
            }
            out.flush();
        } finally {
            in.close();
            out.close();
        }
        if (file.exists()) file.delete();
        tmp.renameTo(file);
    }

    private static long alignUtf8(File file, long pos) throws IOException {
        if (pos <= 0L) return 0L;
        RandomAccessFile raf = new RandomAccessFile(file, "r");
        try {
            long len = raf.length();
            long p = Math.min(pos, len);
            int guard = 0;
            while (p < len && guard < 4) {
                raf.seek(p);
                int b = raf.read();
                if ((b & 0xC0) != 0x80) break;
                p++;
                guard++;
            }
            return p;
        } finally {
            raf.close();
        }
    }

    private static void copyBytes(FileInputStream in, FileOutputStream out, long count) throws IOException {
        byte[] buf = new byte[8192];
        long left = count;
        while (left > 0) {
            int n = in.read(buf, 0, (int) Math.min(buf.length, left));
            if (n <= 0) break;
            out.write(buf, 0, n);
            left -= n;
        }
    }
}
