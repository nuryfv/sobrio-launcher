package app.sobrio.launcher;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Matrix;
import android.media.ExifInterface;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Copias reducidas de las fotos elegidas: no hace falta permiso y el original no se toca. */
final class Photos {
    interface Callback { void onPhoto(Bitmap bitmap, boolean cutout); }

    private static final int MAX = 900;
    private static final ExecutorService WORKER = Executors.newSingleThreadExecutor();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    private Photos() {}

    /** Las recortadas (PNG con transparencia) se guardan como .png y se muestran sin marco. */
    private static File file(Context context, String key, boolean cutout) {
        return new File(folder(context), key.replace('#', '_') + (cutout ? ".png" : ".jpg"));
    }

    private static File folder(Context context) {
        File folder = new File(context.getNoBackupFilesDir(), "photos");
        folder.mkdirs();
        return folder;
    }

    static void delete(Context context, String key) {
        file(context, key, true).delete();
        file(context, key, false).delete();
    }

    static void deleteAll(Context context) {
        File[] files = folder(context).listFiles();
        if (files != null) for (File file : files) file.delete();
    }

    /** bitmap es null si aún no se ha elegido foto. */
    static void load(final Context context, final String key, final Callback callback) {
        WORKER.execute(new Runnable() {
            @Override public void run() {
                final boolean cutout = file(context, key, true).exists();
                Bitmap bitmap = null;
                try {
                    bitmap = BitmapFactory.decodeFile(file(context, key, cutout).getPath());
                } catch (OutOfMemoryError e) {
                    Log.w("Sobrio", "Foto demasiado grande", e);
                }
                reply(callback, bitmap, cutout);
            }
        });
    }

    private static void reply(final Callback callback, final Bitmap bitmap, final boolean cutout) {
        MAIN.post(new Runnable() {
            @Override public void run() { callback.onPhoto(bitmap, cutout); }
        });
    }

    /** Copia, endereza y reduce la foto. bitmap es null si no se pudo leer. */
    static void save(final Context context, final Uri uri, final String key, final Callback callback) {
        WORKER.execute(new Runnable() {
            @Override public void run() {
                File temp = new File(context.getCacheDir(), "photo.tmp");
                Bitmap result = null;
                boolean cutout = false;
                try {
                    copy(context, uri, temp);
                    result = decode(temp.getPath());
                    if (result != null) {
                        cutout = isCutout(result);
                        delete(context, key);
                        try (OutputStream out = new FileOutputStream(file(context, key, cutout))) {
                            result.compress(cutout ? Bitmap.CompressFormat.PNG : Bitmap.CompressFormat.JPEG, 88, out);
                        }
                    }
                } catch (IOException | RuntimeException | OutOfMemoryError e) {
                    Log.w("Sobrio", "Foto no disponible", e);
                    result = null;
                }
                temp.delete();
                reply(callback, result, cutout);
            }
        });
    }

    private static void copy(Context context, Uri uri, File to) throws IOException {
        try (InputStream in = context.getContentResolver().openInputStream(uri); OutputStream out = new FileOutputStream(to)) {
            if (in == null) throw new IOException("no stream");
            byte[] buffer = new byte[16384];
            for (int n; (n = in.read(buffer)) > 0; ) out.write(buffer, 0, n);
        }
    }

    private static Bitmap decode(String path) throws IOException {
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(path, options);
        int longest = Math.max(options.outWidth, options.outHeight);
        if (longest <= 0) return null;
        options = new BitmapFactory.Options();
        options.inSampleSize = Math.max(1, Integer.highestOneBit(longest / MAX));
        Bitmap raw = BitmapFactory.decodeFile(path, options);
        if (raw == null) return null;
        int degrees = 0;
        try {
            int tag = new ExifInterface(path).getAttributeInt(ExifInterface.TAG_ORIENTATION, 1);
            degrees = tag == ExifInterface.ORIENTATION_ROTATE_90 ? 90 : tag == ExifInterface.ORIENTATION_ROTATE_180 ? 180
                    : tag == ExifInterface.ORIENTATION_ROTATE_270 ? 270 : 0;
        } catch (IOException ignored) {
            // Formato sin datos de orientación.
        }
        float scale = Math.min(1, MAX / (float) Math.max(raw.getWidth(), raw.getHeight()));
        if (scale == 1 && degrees == 0) return raw;
        Matrix matrix = new Matrix();
        matrix.postScale(scale, scale);
        matrix.postRotate(degrees);
        return Bitmap.createBitmap(raw, 0, 0, raw.getWidth(), raw.getHeight(), matrix, true);
    }

    private static boolean isCutout(Bitmap bitmap) {
        if (!bitmap.hasAlpha()) return false;
        int right = bitmap.getWidth() - 1, bottom = bitmap.getHeight() - 1, clear = 0;
        int[][] points = {{0, 0}, {right, 0}, {0, bottom}, {right, bottom}, {right / 2, 0}, {0, bottom / 2}, {right, bottom / 2}};
        for (int[] at : points) if (Color.alpha(bitmap.getPixel(at[0], at[1])) < 128) clear++;
        return clear >= 2;
    }
}
