package io.ravenrock.notes.ui;

import java.io.InputStream;
import java.io.OutputStream;

public final class ArchiveCallback {
    public interface ExportWriter {
        void writeTo(OutputStream out) throws Exception;
    }

    public interface ImportReader {
        void readFrom(InputStream in) throws Exception;
    }

    private ArchiveCallback() {
    }
}
