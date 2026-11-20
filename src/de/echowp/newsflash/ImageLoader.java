package de.echowp.newsflash;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Handler;
import android.os.Looper;
import android.util.LruCache;
import android.widget.ImageView;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Lädt Vorschaubilder mit Speicher- und Dateicache. */
public class ImageLoader {
    private final LruCache<String, Bitmap> mem;
    private final File dir;
    private final ExecutorService pool = Executors.newFixedThreadPool(4);
    private final Handler ui = new Handler(Looper.getMainLooper());
    private static final int MAX_BYTES = 6 * 1024 * 1024;

    public ImageLoader(Context c) {
        int kb = (int) (Runtime.getRuntime().maxMemory() / 1024 / 8);
        mem = new LruCache<String, Bitmap>(kb) {
            @Override
            protected int sizeOf(String k, Bitmap b) {
                return b.getByteCount() / 1024;
            }
        };
        dir = new File(c.getCacheDir(), "img");
        dir.mkdirs();
        pool.execute(new Runnable() {
            public void run() {
                try {
                    long old = System.currentTimeMillis() - 5L * 86400000L;
                    File[] fs = dir.listFiles();
                    if (fs != null) for (File f : fs) if (f.lastModified() < old) f.delete();
                } catch (Throwable ignored) {
                }
            }
        });
    }

    public void load(final String url, final ImageView iv) {
        iv.setTag(url);
        Bitmap b = mem.get(url);
        if (b != null) {
            iv.setImageBitmap(b);
            return;
        }
        iv.setImageDrawable(null);
        pool.execute(new Runnable() {
            public void run() {
                final Bitmap bmp = fetch(url);
                if (bmp == null) return;
                mem.put(url, bmp);
                ui.post(new Runnable() {
                    public void run() {
                        if (url.equals(iv.getTag())) iv.setImageBitmap(bmp);
                    }
                });
            }
        });
    }

    private Bitmap fetch(String url) {
        try {
            File f = new File(dir, Fetcher.sha1(url));
            byte[] data = null;
            if (f.exists() && f.length() > 0) data = readAll(new FileInputStream(f));
            if (data == null) {
                data = download(url);
                if (data == null) return null;
                FileOutputStream o = new FileOutputStream(f);
                try {
                    o.write(data);
                } finally {
                    o.close();
                }
            }
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            BitmapFactory.decodeByteArray(data, 0, data.length, o);
            if (o.outWidth <= 0 || o.outHeight <= 0) {
                f.delete();
                return null;
            }
            int s = 1;
            while (o.outWidth / (s * 2) >= 720) s *= 2;
            BitmapFactory.Options o2 = new BitmapFactory.Options();
            o2.inSampleSize = s;
            o2.inPreferredConfig = Bitmap.Config.RGB_565;
            return BitmapFactory.decodeByteArray(data, 0, data.length, o2);
        } catch (Throwable t) {
            return null;
        }
    }

    private byte[] download(String url) throws Exception {
        String u = url;
        for (int hop = 0; hop < 4; hop++) {
            HttpURLConnection c = (HttpURLConnection) new URL(u).openConnection();
            try {
                c.setConnectTimeout(7000);
                c.setReadTimeout(12000);
                c.setRequestProperty("User-Agent", Fetcher.UA);
                int code = c.getResponseCode();
                if (code >= 300 && code < 400) {
                    String loc = c.getHeaderField("Location");
                    if (loc == null) return null;
                    u = new URL(new URL(u), loc).toString();
                    if (!u.startsWith("https://")) return null;
                    continue;
                }
                if (code != 200) return null;
                return readAll(c.getInputStream());
            } finally {
                c.disconnect();
            }
        }
        return null;
    }

    private static byte[] readAll(InputStream in) throws Exception {
        try {
            ByteArrayOutputStream bo = new ByteArrayOutputStream(64 * 1024);
            byte[] buf = new byte[16 * 1024];
            int n;
            while ((n = in.read(buf)) > 0) {
                bo.write(buf, 0, n);
                if (bo.size() > MAX_BYTES) return null;
            }
            return bo.toByteArray();
        } finally {
            try {
                in.close();
            } catch (Exception ignored) {
            }
        }
    }
}
