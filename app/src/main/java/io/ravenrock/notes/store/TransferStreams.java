package io.ravenrock.notes.store;

import java.io.FilterInputStream;
import java.io.FilterOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

public final class TransferStreams {
    public interface Control {
        void awaitIfPaused() throws IOException;
        void onBytes(long delta);
    }

    private TransferStreams() {
    }

    public static final class ControlledInput extends FilterInputStream {
        private final Control ctrl;

        public ControlledInput(InputStream in, Control ctrl) {
            super(in);
            this.ctrl = ctrl;
        }

        @Override
        public int read() throws IOException {
            ctrl.awaitIfPaused();
            int b = in.read();
            if (b >= 0) ctrl.onBytes(1L);
            return b;
        }

        @Override
        public int read(byte[] b, int off, int len) throws IOException {
            ctrl.awaitIfPaused();
            int n = in.read(b, off, len);
            if (n > 0) ctrl.onBytes(n);
            return n;
        }
    }

    public static final class ControlledOutput extends FilterOutputStream {
        private final Control ctrl;

        public ControlledOutput(OutputStream out, Control ctrl) {
            super(out);
            this.ctrl = ctrl;
        }

        @Override
        public void write(int b) throws IOException {
            ctrl.awaitIfPaused();
            out.write(b);
            ctrl.onBytes(1L);
        }

        @Override
        public void write(byte[] b, int off, int len) throws IOException {
            ctrl.awaitIfPaused();
            out.write(b, off, len);
            ctrl.onBytes(len);
        }
    }
}
