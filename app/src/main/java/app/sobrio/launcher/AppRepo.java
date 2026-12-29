package app.sobrio.launcher;

import android.content.Context;
import android.content.pm.LauncherActivityInfo;
import android.content.pm.LauncherApps;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.UserHandle;
import android.os.UserManager;
import android.util.Log;
import android.widget.ImageView;

import java.text.Collator;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Lista de apps instaladas e iconos. Los campos solo se tocan desde el hilo principal. */
final class AppRepo {
    interface Listener { void onAppsChanged(); }

    private static AppRepo instance;

    private final Context context;
    private final Config config;
    final LauncherApps launcherApps;
    private final UserManager userManager;
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());
    private final List<Listener> listeners = new ArrayList<>();
    private final Map<String, Bitmap> icons = new HashMap<>();
    /** Icono original; símbolo monocromo sobre círculo oscuro o claro; o sobre una placa de cristal. */
    static final int NORMAL = 0, DARK = 1, LIGHT = 2, GLASS = 3, GLASS_LIGHT = 4;

    private int iconPx;
    private int iconGeneration;

    List<AppItem> apps = new ArrayList<>();
    boolean loaded;

    static synchronized AppRepo get(Context context) {
        if (instance == null) instance = new AppRepo(context.getApplicationContext());
        return instance;
    }

    private AppRepo(Context context) {
        this.context = context;
        config = Config.get(context);
        launcherApps = (LauncherApps) context.getSystemService(Context.LAUNCHER_APPS_SERVICE);
        userManager = (UserManager) context.getSystemService(Context.USER_SERVICE);
        launcherApps.registerCallback(new LauncherApps.Callback() {
            @Override public void onPackageRemoved(String pkg, UserHandle user) { changed(pkg); }
            @Override public void onPackageAdded(String pkg, UserHandle user) { changed(pkg); }
            @Override public void onPackageChanged(String pkg, UserHandle user) { changed(pkg); }
            @Override public void onPackagesAvailable(String[] pkgs, UserHandle user, boolean replacing) { changed(pkgs); }
            @Override public void onPackagesUnavailable(String[] pkgs, UserHandle user, boolean replacing) { changed(pkgs); }
        }, main);
    }

    void addListener(Listener listener) { if (!listeners.contains(listener)) listeners.add(listener); }
    void removeListener(Listener listener) { listeners.remove(listener); }

    private void changed(String... packages) {
        iconGeneration++;
        for (String pkg : packages) {
            Iterator<String> keys = icons.keySet().iterator();
            while (keys.hasNext()) if (keys.next().startsWith(pkg + "/")) keys.remove();
        }
        reload();
    }

    void reload() {
        worker.execute(new Runnable() {
            @Override public void run() {
                final List<AppItem> found = new ArrayList<>();
                try {
                    for (UserHandle user : userManager.getUserProfiles()) {
                        long serial = userManager.getSerialNumberForUser(user);
                        for (LauncherActivityInfo info : launcherApps.getActivityList(null, user)) {
                            if (info.getComponentName().getPackageName().equals(context.getPackageName())) continue;
                            found.add(new AppItem(info, serial));
                        }
                    }
                } catch (RuntimeException e) {
                    Log.w("Sobrio", "No se pudo leer la lista de apps", e);
                    if (found.isEmpty()) return;
                }
                main.post(new Runnable() {
                    @Override public void run() {
                        apps = found;
                        loaded = true;
                        applyNames();
                        notifyListeners();
                    }
                });
            }
        });
    }

    private void notifyListeners() {
        for (Listener listener : new ArrayList<>(listeners)) listener.onAppsChanged();
    }

    /** Aplica los nombres personalizados y reordena alfabéticamente. */
    void applyNames() {
        Map<String, String> renames = config.renames();
        for (AppItem app : apps) {
            String custom = renames.get(app.key);
            app.setName(custom != null ? custom : app.label);
        }
        final Collator collator = Collator.getInstance();
        Collections.sort(apps, new Comparator<AppItem>() {
            @Override public int compare(AppItem a, AppItem b) {
                int byName = collator.compare(a.name, b.name);
                return byName != 0 ? byName : a.key.compareTo(b.key);
            }
        });
    }

    AppItem find(String key) {
        for (AppItem app : apps) if (app.key.equals(key)) return app;
        return null;
    }

    List<AppItem> favorites() {
        List<AppItem> out = new ArrayList<>();
        for (String key : config.list("favorites")) {
            AppItem app = find(key);
            if (app != null) out.add(app);
        }
        return out;
    }

    List<String> installedKeys() {
        List<String> out = new ArrayList<>();
        for (AppItem app : apps) out.add(app.key);
        return out;
    }

    /** Apps visibles que coinciden con la búsqueda, las mejores primero. */
    List<AppItem> search(String query) {
        String q = Logic.normalize(query);
        List<String> hidden = config.list("hidden");
        List<List<AppItem>> byRank = new ArrayList<>();
        for (int i = 0; i < 3; i++) byRank.add(new ArrayList<AppItem>());
        for (AppItem app : apps) {
            if (hidden.contains(app.key)) continue;
            int rank = Logic.rank(app.normalized, q);
            if (rank >= 0) byRank.get(rank).add(app);
        }
        List<AppItem> out = byRank.get(0);
        out.addAll(byRank.get(1));
        out.addAll(byRank.get(2));
        return out;
    }

    /** Pone el icono en la vista; si no está en memoria lo dibuja en segundo plano. */
    void loadIcon(final AppItem app, final ImageView view, final int px, final int look) {
        final String id = app.key + "@" + look;
        if (px != iconPx) {
            icons.clear();
            iconPx = px;
            iconGeneration++;
        }
        view.setTag(id);
        Bitmap cached = icons.get(id);
        view.setImageBitmap(cached);
        if (cached != null) return;
        final int generation = iconGeneration;
        worker.execute(new Runnable() {
            @Override public void run() {
                final Bitmap bitmap = look == NORMAL ? render(app, px) : renderMono(app, px, look);
                if (bitmap == null) return;
                main.post(new Runnable() {
                    @Override public void run() {
                        if (generation == iconGeneration) icons.put(id, bitmap);
                        if (id.equals(view.getTag())) view.setImageBitmap(bitmap);
                    }
                });
            }
        });
    }

    /** Usa el icono temático de la app (Android 13 o superior) o, si no lo tiene, su versión en gris. */
    private Bitmap renderMono(AppItem app, int px, int look) {
        boolean glass = look >= GLASS;
        int plate = look == LIGHT ? 0xFFE4E5E7 : look == DARK ? 0xFF101112 : look == GLASS ? 0x38DCE8F5 : 0x80FFFFFF;
        int ink = look == LIGHT || look == GLASS_LIGHT ? 0xFF17202A : 0xFFF2F5F8;
        try {
            Drawable icon = app.info.getIcon(0);
            if (icon == null) icon = context.getPackageManager().getDefaultActivityIcon();
            boolean adaptive = icon.getClass().getName().equals("android.graphics.drawable.AdaptiveIconDrawable");
            Bitmap content = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888);
            Drawable symbol = adaptive ? monochrome(icon) : null;
            if (symbol != null) {
                symbol = symbol.mutate();
                symbol.setTint(ink);
                int extra = px / 4; // Las capas miden 108 de las que se ven 72.
                symbol.setBounds(-extra, -extra, px + extra, px + extra);
                symbol.draw(new Canvas(content));
            } else {
                Bitmap plain = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888);
                int inset = adaptive ? 0 : px / 6;
                icon.setBounds(inset, inset, px - inset, px - inset);
                icon.draw(new Canvas(plain));
                ColorMatrix gray = new ColorMatrix();
                gray.setSaturation(0);
                Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG);
                paint.setColorFilter(new ColorMatrixColorFilter(gray));
                if (glass) paint.setAlpha(200); // Deja ver un poco el fondo.
                new Canvas(content).drawBitmap(plain, 0, 0, paint);
                plain.recycle();
            }
            Bitmap out = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(out);
            Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
            float edge = glass ? Math.max(1, px / 70f) : 0, radius = glass ? px * 0.27f : px / 2f;
            RectF shape = new RectF(edge, edge, px - edge, px - edge);
            paint.setColor(plate);
            canvas.drawRoundRect(shape, radius, radius, paint);
            paint.setColor(0xFFFFFFFF);
            paint.setShader(new BitmapShader(content, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP));
            canvas.drawRoundRect(shape, radius, radius, paint);
            if (glass) {
                paint.setShader(null);
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(edge);
                paint.setColor(look == GLASS ? 0x52E8F1FA : 0xB3FFFFFF);
                canvas.drawRoundRect(shape, radius, radius, paint);
            }
            return out;
        } catch (RuntimeException e) {
            Log.w("Sobrio", "Icono monocromo no disponible: " + app.key, e);
            return render(app, px);
        }
    }

    /** Icono temático de la app, desde Android 13; null si no lo tiene. */
    private static Drawable monochrome(Drawable adaptive) {
        if (Build.VERSION.SDK_INT < 33) return null;
        try {
            return (Drawable) adaptive.getClass().getMethod("getMonochrome").invoke(adaptive);
        } catch (ReflectiveOperationException | RuntimeException e) {
            return null;
        }
    }

    private Bitmap render(AppItem app, int px) {
        try {
            Drawable icon = app.info.getBadgedIcon(0);
            if (icon == null) icon = context.getPackageManager().getDefaultActivityIcon();
            Bitmap bitmap = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888);
            icon.setBounds(0, 0, px, px);
            icon.draw(new Canvas(bitmap));
            return bitmap;
        } catch (RuntimeException e) {
            Log.w("Sobrio", "Icono no disponible: " + app.key, e);
            return null;
        }
    }
}
