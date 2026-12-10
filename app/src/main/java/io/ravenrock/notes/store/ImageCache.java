package io.ravenrock.notes.store;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.util.LruCache;

import java.io.File;

public class ImageCache {
    public static final int THUMB_MAX_PX = 1080;
    private final LruCache<String, Bitmap> cache;

    public ImageCache() {
        long maxMem = Runtime.getRuntime().maxMemory();
        int sizeKb = (int) Math.max(4096L, Math.min(32768L, maxMem / 1024L / 12L));
        cache = new LruCache<String, Bitmap>(sizeKb) {
            @Override
            protected int sizeOf(String key, Bitmap value) {
                return value.getByteCount() / 1024;
            }
        };
    }

    public Bitmap getThumb(String id, File file) {
        if (id == null || file == null || !file.exists()) {
            return null;
        }
        Bitmap hit = cache.get(id);
        if (hit != null && !hit.isRecycled()) {
            return hit;
        }
        Bitmap bmp = decodeThumb(file, THUMB_MAX_PX);
        if (bmp != null) {
            cache.put(id, bmp);
        }
        return bmp;
    }

    public void evict(String id) {
        if (id != null) {
            cache.remove(id);
        }
    }

    public static Bitmap decodeThumb(File file, int maxPx) {
        try {
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(file.getAbsolutePath(), bounds);
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
                return null;
            }
            int sample = 1;
            while (bounds.outWidth / (sample * 2) >= maxPx || bounds.outHeight / (sample * 2) >= maxPx) {
                sample *= 2;
            }
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inSampleSize = sample;
            opts.inPreferredConfig = Bitmap.Config.ARGB_8888;
            return BitmapFactory.decodeFile(file.getAbsolutePath(), opts);
        } catch (OutOfMemoryError oom) {
            System.gc();
            return null;
        } catch (Exception e) {
            return null;
        }
    }
}
