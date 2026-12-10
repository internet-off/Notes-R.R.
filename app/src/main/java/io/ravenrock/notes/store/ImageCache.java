package io.ravenrock.notes.store;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.util.LruCache;

import java.io.File;

public class ImageCache {
    public static final int THUMB_MAX_PX = 640;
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
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(file.getAbsolutePath(), bounds);
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            return null;
        }
        BitmapFactory.Options opts = new BitmapFactory.Options();
        opts.inSampleSize = computeSampleSize(bounds.outWidth, bounds.outHeight, THUMB_MAX_PX);
        opts.inPreferredConfig = Bitmap.Config.ARGB_8888;
        Bitmap decoded = BitmapFactory.decodeFile(file.getAbsolutePath(), opts);
        if (decoded != null) {
            cache.put(key, decoded);
        }
        return decoded;
    }

    public void evict(String id) {
        if (id != null) {
            cache.remove("t_" + id);
        }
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
