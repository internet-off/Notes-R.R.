package io.ravenrock.notes.store;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.util.LruCache;

import java.io.File;

public class ImageCache {
    public static final int THUMB_MAX_PX = 240;
    private final LruCache<String, Bitmap> cache;

    public ImageCache() {
        int maxKb = (int) (Runtime.getRuntime().maxMemory() / 1024L);
        int cacheKb = Math.max(1024, maxKb / 16);
        this.cache = new LruCache<String, Bitmap>(cacheKb) {
            @Override
            protected int sizeOf(String key, Bitmap value) {
                return Math.max(1, value.getByteCount() / 1024);
            }
        };
    }

    public Bitmap getThumb(String id, File file) {
        if (id == null || file == null || !file.exists()) {
            return null;
        }
        String key = "t_" + id;
        Bitmap cached = cache.get(key);
        if (cached != null && !cached.isRecycled()) {
            return cached;
        }
        Bitmap decoded = decodeSampled(file, THUMB_MAX_PX);
        if (decoded != null) {
            cache.put(key, decoded);
        }
        return decoded;
    }

    public Bitmap decodeFull(File file, int maxSidePx) {
        if (file == null || !file.exists()) {
            return null;
        }
        return decodeSampled(file, Math.max(THUMB_MAX_PX, maxSidePx));
    }

    public void evict(String id) {
        if (id != null) {
            cache.remove("t_" + id);
        }
    }

    private Bitmap decodeSampled(File file, int maxSidePx) {
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(file.getAbsolutePath(), bounds);
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            return null;
        }
        BitmapFactory.Options opts = new BitmapFactory.Options();
        opts.inSampleSize = computeSampleSize(bounds.outWidth, bounds.outHeight, maxSidePx);
        opts.inPreferredConfig = Bitmap.Config.RGB_565;
        return BitmapFactory.decodeFile(file.getAbsolutePath(), opts);
    }

    private int computeSampleSize(int width, int height, int maxSidePx) {
        int sample = 1;
        int longest = Math.max(width, height);
        while (longest / sample > maxSidePx) {
            sample *= 2;
        }
        return sample;
    }
}
