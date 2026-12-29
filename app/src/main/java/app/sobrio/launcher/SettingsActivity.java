package app.sobrio.launcher;

import android.app.Activity;
import android.app.AlertDialog;
import android.appwidget.AppWidgetHost;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.widget.CompoundButton;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONException;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;

/** Todos los ajustes en una sola página. Cada cambio se guarda al instante. */
public final class SettingsActivity extends Activity implements AppRepo.Listener {
    private static final int MATCH = ViewGroup.LayoutParams.MATCH_PARENT;
    private static final int WRAP = ViewGroup.LayoutParams.WRAP_CONTENT;
    private static final int EXPORT = 1, IMPORT = 2;
    private static final int MAX_FILE_BYTES = 512 * 1024;

    private Config config;
    private AppRepo repo;
    private Palette palette;
    private ScrollView scroll;
    private LinearLayout list;

    @Override protected void onCreate(Bundle state) {
        config = Config.get(this);
        repo = AppRepo.get(this);
        palette = Palette.of(this, config);
        setTheme(palette.dark ? android.R.style.Theme_Material_NoActionBar
                : android.R.style.Theme_Material_Light_NoActionBar);
        super.onCreate(state);
        config.setFlag("hint_done");
        palette.applyBars(getWindow(), false);

        scroll = new ScrollView(this);
        scroll.setId(R.id.settings_scroll); // Conserva la posición al girar o cambiar de tema.
        scroll.setBackgroundColor(palette.drawer);
        scroll.setClipToPadding(false);
        scroll.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
            @Override public WindowInsets onApplyWindowInsets(View v, WindowInsets insets) {
                v.setPadding(insets.getSystemWindowInsetLeft(), insets.getSystemWindowInsetTop(),
                        insets.getSystemWindowInsetRight(), insets.getSystemWindowInsetBottom());
                return insets.consumeSystemWindowInsets();
            }
        });
        list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(0, dp(24), 0, dp(48));
        // En pantallas anchas la columna no pasa de 680 dp, para que se lea bien.
        int width = Math.min(getResources().getConfiguration().screenWidthDp, 680);
        scroll.addView(list, new FrameLayout.LayoutParams(dp(width), WRAP, Gravity.CENTER_HORIZONTAL));
        setContentView(scroll);
        fill();
        if (!repo.loaded) repo.reload();
    }

    @Override protected void onStart() {
        super.onStart();
        repo.addListener(this);
    }

    @Override protected void onResume() {
        super.onResume();
        fill(); // Refleja si Sobrio ya es la pantalla de inicio.
    }

    @Override protected void onStop() {
        super.onStop();
        repo.removeListener(this);
    }

    @Override public void onAppsChanged() { fill(); }

    private int dp(float value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    // ---- Página ----

    private void fill() {
        list.removeAllViews();
        TextView title = text(30, palette.text);
        title.setText(R.string.settings);
        title.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        title.setPadding(dp(24), dp(8), dp(24), dp(8));
        list.addView(title);

        action(R.string.default_launcher, getString(isDefault() ? R.string.default_yes : R.string.default_no), new Runnable() {
            @Override public void run() { open(new Intent(Settings.ACTION_HOME_SETTINGS)); }
        });

        choice(R.string.home_style, "home_style", R.string.style_classic, R.string.style_dots, R.string.style_glass);
        final boolean dots = !config.is("home_style", "classic"), glass = config.is("home_style", "glass");

        section(R.string.sec_home);
        action(R.string.pick_favorites, count(repo.favorites().size()), new Runnable() {
            @Override public void run() { pickApps(R.string.pick_favorites, "favorites"); }
        });
        action(R.string.order_favorites, null, new Runnable() {
            @Override public void run() { orderFavorites(); }
        });
        if (dots) cardRows(glass);
        else classicRows();

        section(R.string.sec_apps);
        choice(R.string.style, "style", R.string.style_icons_text, R.string.style_icons, R.string.style_text);
        if (dots) toggle(glass ? R.string.glass_icons : R.string.mono_icons, "mono_icons");
        else toggle(R.string.grayscale, "grayscale");
        slider(R.string.icon_size, "icon_size", 4);
        slider(R.string.text_size, "text_size", 1);
        slider(R.string.cols_drawer, "cols_drawer", 1);
        toggle(R.string.auto_keyboard, "auto_keyboard");
        action(R.string.hidden_apps, count(hiddenCount()), new Runnable() {
            @Override public void run() { pickApps(R.string.hidden_apps, "hidden"); }
        });

        section(R.string.sec_look);
        choice(R.string.theme, "theme", R.string.theme_system, R.string.theme_light, R.string.theme_dark, R.string.theme_black);
        if (glass) {
            choice(R.string.glass_tint, "glass_tint", R.string.tint_navy, R.string.tint_graphite, R.string.tint_forest, R.string.tint_plum);
            toggle(R.string.glass_grid, "glass_grid");
            toggle(R.string.photo_tint, "photo_tint");
        }
        choice(R.string.background, "background", R.string.bg_solid, R.string.bg_wallpaper);
        if (config.is("background", "wallpaper")) {
            slider(R.string.dim, "dim", 5);
            action(R.string.change_wallpaper, null, new Runnable() {
                @Override public void run() {
                    open(Intent.createChooser(new Intent(Intent.ACTION_SET_WALLPAPER), getString(R.string.change_wallpaper)));
                }
            });
        }

        section(R.string.sec_screen);
        choice(R.string.orientation, "orientation", R.string.orient_auto, R.string.orient_landscape, R.string.orient_portrait);
        toggle(R.string.fullscreen, "fullscreen");
        // La barra de tareas existe en pantallas grandes desde Android 12L.
        if (Build.VERSION.SDK_INT >= 32 && getResources().getConfiguration().smallestScreenWidthDp >= 600) {
            action(R.string.taskbar, getString(R.string.taskbar_sub), new Runnable() {
                @Override public void run() { taskbarHelp(); }
            });
        }

        section(R.string.sec_backup);
        action(R.string.export, getString(R.string.export_sub), new Runnable() {
            @Override public void run() {
                openForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                        .setType("application/json").putExtra(Intent.EXTRA_TITLE, "sobrio.json"), EXPORT);
            }
        });
        action(R.string.import_, null, new Runnable() {
            @Override public void run() {
                openForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                        .setType("*/*"), IMPORT);
            }
        });
        action(R.string.reset_all, null, new Runnable() {
            @Override public void run() { confirmReset(); }
        });
    }

    private void classicRows() {
        choice(R.string.layout, "layout", R.string.layout_split, R.string.layout_centered);
        choice(R.string.align, "align", R.string.align_center, R.string.align_left);
        toggle(R.string.show_clock, "show_clock");
        slider(R.string.clock_size, "clock_size", 4);
        toggle(R.string.show_date, "show_date");
        toggle(R.string.show_battery, "show_battery");
        toggle(R.string.apps_button, "apps_button");
        slider(R.string.cols_home, "cols_home", 1);
    }

    private void cardRows(boolean glass) {
        final Runnable refill = new Runnable() {
            @Override public void run() { fill(); }
        };
        if (glass) slider(R.string.glass_cell, "glass_cell", 2);
        else slider(R.string.card_cols, "card_cols", 1);
        toggle(R.string.show_dock, "show_dock");
        String name = config.str("user_name");
        action(R.string.user_name, name.isEmpty() ? getString(R.string.not_set) : name, new Runnable() {
            @Override public void run() { CardHome.askText(SettingsActivity.this, palette, R.string.user_name, "user_name", refill); }
        });
        String phrase = config.str("phrase");
        action(R.string.phrase, phrase.isEmpty() ? getString(R.string.phrase_default) : phrase, new Runnable() {
            @Override public void run() { CardHome.askText(SettingsActivity.this, palette, R.string.phrase, "phrase", refill); }
        });
        String city = config.str("city").split("\\|")[0];
        action(R.string.city, (city.isEmpty() ? getString(R.string.not_set) : city) + " · " + getString(R.string.weather_source), new Runnable() {
            @Override public void run() { CardHome.askCity(SettingsActivity.this, palette, refill); }
        });
        if (!city.isEmpty()) action(R.string.city_remove, null, new Runnable() {
            @Override public void run() {
                config.set("city", "");
                fill();
            }
        });
    }

    private String count(int n) { return getString(R.string.count_apps, n); }

    private int hiddenCount() {
        int n = 0;
        for (String key : config.list("hidden")) if (repo.find(key) != null) n++;
        return n;
    }

    // ---- Tipos de fila ----

    private TextView text(float sp, int color) {
        TextView view = new TextView(this);
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        view.setTextColor(color);
        return view;
    }

    private void section(int title) {
        TextView view = text(14, palette.muted);
        view.setText(title);
        view.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        view.setPadding(dp(24), dp(32), dp(24), dp(8));
        list.addView(view);
    }

    private LinearLayout row() {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(dp(60));
        row.setPadding(dp(24), dp(10), dp(24), dp(10));
        row.setBackground(palette.touch(dp(12)));
        list.addView(row, new LinearLayout.LayoutParams(MATCH, WRAP));
        return row;
    }

    private TextView label(int title) {
        TextView view = text(17, palette.text);
        view.setText(title);
        return view;
    }

    private void action(int title, String subtitle, final Runnable run) {
        LinearLayout row = row();
        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.addView(label(title));
        if (subtitle != null) {
            TextView sub = text(14, palette.muted);
            sub.setText(subtitle);
            texts.addView(sub);
        }
        row.addView(texts, new LinearLayout.LayoutParams(0, WRAP, 1));
        row.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { run.run(); }
        });
    }

    private void toggle(int title, final String key) {
        LinearLayout row = row();
        row.addView(label(title), new LinearLayout.LayoutParams(0, WRAP, 1));
        final Switch control = new Switch(this);
        control.setChecked(config.bool(key));
        control.setContentDescription(getString(title));
        control.setSaveEnabled(false);
        control.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override public void onCheckedChanged(CompoundButton b, boolean on) { config.set(key, on); }
        });
        row.addView(control);
        row.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { control.toggle(); }
        });
    }

    private void choice(final int title, final String key, int... names) {
        final String[] options = Logic.SPECS.get(key).options;
        final String[] labels = new String[names.length];
        int current = 0;
        for (int i = 0; i < names.length; i++) {
            labels[i] = getString(names[i]);
            if (options[i].equals(config.str(key))) current = i;
        }
        final int selected = current;
        action(title, labels[current], new Runnable() {
            @Override public void run() {
                new AlertDialog.Builder(SettingsActivity.this, palette.dialogTheme).setTitle(title)
                        .setSingleChoiceItems(labels, selected, new DialogInterface.OnClickListener() {
                            @Override public void onClick(DialogInterface d, int which) {
                                d.dismiss();
                                config.set(key, options[which]);
                                if (key.equals("theme")) recreate();
                                else fill();
                            }
                        })
                        .setNegativeButton(R.string.cancel, null).show();
            }
        });
    }

    private void slider(int title, final String key, final int step) {
        final Logic.Spec spec = Logic.SPECS.get(key);
        LinearLayout row = row();
        row.setBackground(null);
        row.addView(label(title), new LinearLayout.LayoutParams(0, WRAP, 5));
        SeekBar bar = new SeekBar(this);
        bar.setMax((spec.max - spec.min) / step);
        bar.setProgress((config.num(key) - spec.min) / step);
        bar.setContentDescription(getString(title));
        bar.setSaveEnabled(false);
        row.addView(bar, new LinearLayout.LayoutParams(0, dp(48), 5));
        final TextView value = text(15, palette.muted);
        value.setGravity(Gravity.END);
        value.setText(sliderValue(key, config.num(key)));
        row.addView(value, new LinearLayout.LayoutParams(dp(92), WRAP));
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar b, int progress, boolean fromUser) {
                if (!fromUser) return;
                int number = spec.min + progress * step;
                value.setText(sliderValue(key, number));
                config.set(key, number);
            }
            @Override public void onStartTrackingTouch(SeekBar b) {}
            @Override public void onStopTrackingTouch(SeekBar b) {}
        });
    }

    private String sliderValue(String key, int n) {
        if ((key.startsWith("cols_") || key.equals("card_cols")) && n == 0) return getString(R.string.auto);
        return key.equals("dim") ? n + " %" : String.valueOf(n);
    }

    // ---- Diálogos de apps ----

    private void pickApps(int title, final String key) {
        final List<AppItem> apps = new ArrayList<>(repo.apps);
        final List<String> chosen = config.list(key);
        String[] names = new String[apps.size()];
        boolean[] checked = new boolean[apps.size()];
        for (int i = 0; i < names.length; i++) {
            names[i] = apps.get(i).name;
            checked[i] = chosen.contains(apps.get(i).key);
        }
        new AlertDialog.Builder(this, palette.dialogTheme).setTitle(title)
                .setMultiChoiceItems(names, checked, new DialogInterface.OnMultiChoiceClickListener() {
                    @Override public void onClick(DialogInterface d, int which, boolean on) {
                        String app = apps.get(which).key;
                        chosen.remove(app);
                        if (on) chosen.add(app);
                    }
                })
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.done, new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int which) {
                        config.setList(key, chosen);
                        fill();
                    }
                }).show();
    }

    private void orderFavorites() {
        ScrollView holder = new ScrollView(this);
        LinearLayout rows = new LinearLayout(this);
        rows.setOrientation(LinearLayout.VERTICAL);
        rows.setPadding(dp(24), dp(12), dp(12), 0);
        holder.addView(rows);
        fillOrder(rows);
        new AlertDialog.Builder(this, palette.dialogTheme).setTitle(R.string.order_favorites)
                .setView(holder).setPositiveButton(R.string.done, null).show();
    }

    private void fillOrder(LinearLayout rows) {
        rows.removeAllViews();
        List<AppItem> favorites = repo.favorites();
        if (favorites.isEmpty()) {
            TextView none = text(16, palette.muted);
            none.setText(R.string.no_favorites);
            rows.addView(none);
        }
        for (int i = 0; i < favorites.size(); i++) {
            LinearLayout row = new LinearLayout(this);
            row.setGravity(Gravity.CENTER_VERTICAL);
            TextView name = text(16, palette.text);
            name.setText(favorites.get(i).name);
            row.addView(name, new LinearLayout.LayoutParams(0, WRAP, 1));
            arrow(rows, row, favorites.get(i), "▲", R.string.move_left, -1, i > 0);
            arrow(rows, row, favorites.get(i), "▼", R.string.move_right, 1, i < favorites.size() - 1);
            rows.addView(row);
        }
    }

    private void arrow(final LinearLayout rows, LinearLayout row, final AppItem app, String symbol,
                       int description, final int step, boolean enabled) {
        TextView button = text(16, palette.text);
        button.setText(symbol);
        button.setGravity(Gravity.CENTER);
        button.setContentDescription(getString(description) + ": " + app.name);
        button.setBackground(palette.touch(dp(24)));
        button.setEnabled(enabled);
        button.setAlpha(enabled ? 1 : 0.25f);
        if (enabled) button.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                config.setList("favorites", Logic.move(config.list("favorites"), repo.installedKeys(), app.key, step));
                fillOrder(rows);
            }
        });
        row.addView(button, new LinearLayout.LayoutParams(dp(52), dp(48)));
    }

    private void confirmReset() {
        new AlertDialog.Builder(this, palette.dialogTheme).setTitle(R.string.reset_all)
                .setMessage(R.string.reset_confirm)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.reset, new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int which) {
                        new AppWidgetHost(getApplicationContext(), CardHome.HOST_ID).deleteHost();
                        Photos.deleteAll(getApplicationContext());
                        config.reset();
                        repo.reload(); // Restaura nombres y favoritos sugeridos.
                        recreate();
                    }
                }).show();
    }

    // ---- Sistema y archivos ----

    /** Launcher que venía con la tablet: es quien dibuja la barra de tareas. */
    private ResolveInfo originalLauncher() {
        ResolveInfo best = null;
        for (ResolveInfo info : getPackageManager().queryIntentActivities(
                new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), 0)) {
            String pkg = info.activityInfo.packageName;
            boolean system = (info.activityInfo.applicationInfo.flags & ApplicationInfo.FLAG_SYSTEM) != 0;
            if (!system || pkg.equals(getPackageName()) || pkg.equals("com.android.settings")) continue;
            if (pkg.equals("com.tblenovo.launcher") || pkg.equals("com.zui.launcher")) return info;
            if (best == null || info.priority > best.priority) best = info;
        }
        return best;
    }

    private void taskbarHelp() {
        final ResolveInfo launcher = originalLauncher();
        AlertDialog.Builder builder = new AlertDialog.Builder(this, palette.dialogTheme)
                .setTitle(R.string.taskbar).setMessage(R.string.taskbar_help).setNegativeButton(R.string.cancel, null);
        if (launcher != null) {
            final String pkg = launcher.activityInfo.packageName;
            final Intent home = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
                    .setClassName(pkg, launcher.activityInfo.name);
            builder.setPositiveButton(R.string.taskbar_launcher, new DialogInterface.OnClickListener() {
                @Override public void onClick(DialogInterface d, int which) { open(home); }
            });
            final Intent preferences = new Intent("android.intent.action.APPLICATION_PREFERENCES").setPackage(pkg);
            if (getPackageManager().resolveActivity(preferences, 0) != null)
                builder.setNeutralButton(R.string.taskbar_settings, new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int which) { open(preferences); }
                });
        }
        builder.show();
    }

    private boolean isDefault() {
        ResolveInfo home = getPackageManager().resolveActivity(
                new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), PackageManager.MATCH_DEFAULT_ONLY);
        return home != null && home.activityInfo != null && getPackageName().equals(home.activityInfo.packageName);
    }

    private void toast(int message) { Toast.makeText(this, message, Toast.LENGTH_SHORT).show(); }

    private void open(Intent intent) {
        try {
            startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (RuntimeException e) {
            toast(R.string.not_available);
        }
    }

    private void openForResult(Intent intent, int request) {
        try {
            startActivityForResult(intent, request);
        } catch (RuntimeException e) {
            toast(R.string.not_available);
        }
    }

    @Override protected void onActivityResult(int request, int result, Intent data) {
        if (result != RESULT_OK || data == null || data.getData() == null) return;
        try {
            if (request == EXPORT) {
                write(data.getData(), config.exportJson());
                toast(R.string.export_ok);
            } else if (request == IMPORT) {
                config.importJson(read(data.getData()));
                repo.applyNames();
                toast(R.string.import_ok);
                recreate();
            }
        } catch (IOException | JSONException | RuntimeException e) {
            toast(R.string.file_error);
        }
    }

    private void write(Uri uri, String content) throws IOException {
        try (OutputStream out = getContentResolver().openOutputStream(uri, "wt")) {
            if (out == null) throw new IOException("no stream");
            out.write(content.getBytes("UTF-8"));
        }
    }

    private String read(Uri uri) throws IOException {
        try (InputStream in = getContentResolver().openInputStream(uri)) {
            if (in == null) throw new IOException("no stream");
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            for (int n; (n = in.read(buffer)) > 0; ) {
                out.write(buffer, 0, n);
                if (out.size() > MAX_FILE_BYTES) throw new IOException("too large");
            }
            return out.toString("UTF-8");
        }
    }
}
