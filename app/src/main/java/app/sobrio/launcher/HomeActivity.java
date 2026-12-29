package app.sobrio.launcher;

import android.app.Activity;
import android.app.AlertDialog;
import android.appwidget.AppWidgetHost;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.res.Configuration;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.os.BatteryManager;
import android.os.Bundle;
import android.provider.AlarmClock;
import android.provider.MediaStore;
import android.provider.Settings;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.text.format.DateFormat;
import android.util.TypedValue;
import android.view.ContextThemeWrapper;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.GridView;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** Pantalla de inicio y lista de todas las apps. */
public final class HomeActivity extends Activity implements AppRepo.Listener, CardHome.Host {
    private static final int MATCH = ViewGroup.LayoutParams.MATCH_PARENT;
    private static final int WRAP = ViewGroup.LayoutParams.WRAP_CONTENT;

    private Config config;
    private AppRepo repo;
    private Palette palette;
    private Cells cells;
    private int builtRevision;
    private AppWidgetHost widgetHost;
    private CardHome dots;

    private SwipeFrame root;
    private FrameLayout home;
    private TextView clock, date;
    private ScrollView favoritesScroll;
    private LinearLayout favoritesBox;

    private LinearLayout drawer;
    private EditText search;
    private GridView grid;
    private TextView empty;
    private boolean drawerOpen;
    private List<AppItem> results = new ArrayList<>();
    private final ResultsAdapter adapter = new ResultsAdapter();

    private int battery = -1, batteryStatus;
    private boolean visible;
    private final BroadcastReceiver ticks = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) {
            if (Intent.ACTION_BATTERY_CHANGED.equals(intent.getAction())) {
                int level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
                int scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
                battery = level < 0 || scale <= 0 ? -1 : level * 100 / scale;
                batteryStatus = intent.getIntExtra(BatteryManager.EXTRA_STATUS, 0);
                if (dots != null) dots.battery(battery, batteryStatus);
                if (dots != null) return;
            }
            if (dots != null) dots.minute();
            else updateClock();
        }
    };

    // ---- Ciclo de vida ----

    @Override protected void onCreate(Bundle state) {
        super.onCreate(null); // La interfaz se reconstruye siempre desde los ajustes.
        config = Config.get(this);
        repo = AppRepo.get(this);
        widgetHost = new AppWidgetHost(getApplicationContext(), CardHome.HOST_ID);
        build();
        repo.reload();
    }

    @Override protected void onStart() {
        super.onStart();
        visible = true;
        repo.addListener(this);
        if (builtRevision != config.revision) build();
        else showFavorites();
        if (dots != null) dots.start();
        IntentFilter filter = new IntentFilter(Intent.ACTION_TIME_TICK);
        filter.addAction(Intent.ACTION_TIME_CHANGED);
        filter.addAction(Intent.ACTION_TIMEZONE_CHANGED);
        filter.addAction(Intent.ACTION_BATTERY_CHANGED);
        registerReceiver(ticks, filter);
        updateClock();
    }

    @Override protected void onResume() {
        super.onResume();
        if (dots != null) dots.resumed();
    }

    @Override protected void onActivityResult(int request, int result, Intent data) {
        if (dots != null && (request == CardHome.BIND || request == CardHome.CONFIGURE || request == CardHome.PHOTO))
            dots.onResult(request, result == RESULT_OK, data);
    }

    @Override public void onRequestPermissionsResult(int request, String[] permissions, int[] results) {
        if (dots != null && request == CardHome.CALENDAR) dots.onCalendarAnswer();
    }

    @Override protected void onStop() {
        super.onStop();
        visible = false;
        if (dots != null) dots.stop();
        unregisterReceiver(ticks);
        repo.removeListener(this);
        closeDrawer(false);
    }

    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        if (dots != null) dots.stopEditing();
        if (dots != null && !drawerOpen) dots.restorePage(0);
        closeDrawer(true); // Botón de inicio estando ya en inicio.
    }

    @Override public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        build();
    }

    @Override public void onBackPressed() {
        if (!drawerOpen && dots != null) dots.stopEditing();
        closeDrawer(true); // Una pantalla de inicio nunca se cierra con "atrás".
    }

    @Override public boolean onKeyDown(int keyCode, KeyEvent event) {
        // Con teclado físico basta con empezar a escribir para buscar.
        int c = event.getUnicodeChar();
        if (!search.hasFocus() && event.getRepeatCount() == 0 && !event.isCtrlPressed() && !event.isAltPressed()
                && !event.isMetaPressed() && c > 0 && Character.isLetterOrDigit(c)) {
            openDrawer(true);
            search.requestFocus();
            search.append(new String(Character.toChars(c)));
            search.setSelection(search.length());
            return true;
        }
        return super.onKeyDown(keyCode, event);
    }

    @Override public void onAppsChanged() {
        showFavorites();
        if (drawerOpen) showResults();
    }

    // ---- Construcción ----

    private int dp(float value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private void build() {
        final boolean reopen = drawerOpen;
        final String query = search == null ? "" : search.getText().toString();
        builtRevision = config.revision;
        drawerOpen = false;
        palette = Palette.of(this, config);
        cells = new Cells(this, config, palette, repo);
        applyWindow();

        root = new SwipeFrame(this);
        root.setListener(new SwipeFrame.Listener() {
            @Override public boolean onSwipe(boolean up, float x, float y) {
                if (!drawerOpen) {
                    if (dots != null && dots.isEditing()) return false;
                    if (SwipeFrame.canScroll(home, x, y, up ? 1 : -1)) return false;
                    openDrawer(!up || config.bool("auto_keyboard"));
                    return true;
                }
                if (up || grid.canScrollVertically(-1)) return false;
                closeDrawer(true);
                return true;
            }
            @Override public boolean onSwipeSide(boolean toLeft, float x, float y) {
                return !drawerOpen && dots != null && !SwipeFrame.canScroll(home, x, y, toLeft ? 1 : -1, true)
                        && dots.swipePage(toLeft);
            }
        });

        home = new FrameLayout(this);
        int page = dots == null ? 0 : dots.page();
        if (dots != null) dots.stop();
        dots = null;
        if (!config.is("home_style", "classic")) {
            dots = new CardHome(this, this, config, repo, palette, widgetHost);
            home.addView(dots.view, new FrameLayout.LayoutParams(MATCH, MATCH));
            dots.restorePage(page);
            dots.battery(battery, batteryStatus);
        } else {
            buildHome();
        }
        root.addView(home, new FrameLayout.LayoutParams(MATCH, MATCH));

        drawer = new LinearLayout(this);
        buildDrawer();
        drawer.setVisibility(View.GONE);
        root.addView(drawer, new FrameLayout.LayoutParams(MATCH, MATCH));

        root.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
            @Override public WindowInsets onApplyWindowInsets(View v, WindowInsets insets) {
                int left = insets.getSystemWindowInsetLeft(), top = insets.getSystemWindowInsetTop();
                int right = insets.getSystemWindowInsetRight(), bottom = insets.getSystemWindowInsetBottom();
                home.setPadding(left + dp(32), top + dp(32), right + dp(32), bottom + dp(16));
                drawer.setPadding(left + dp(24), top + dp(16), right + dp(24), bottom);
                return insets.consumeSystemWindowInsets();
            }
        });
        setContentView(root);
        root.requestApplyInsets();

        showFavorites();
        if (dots == null) updateClock();
        else if (visible) dots.start();
        if (reopen) {
            openDrawer(false);
            search.setText(query);
            search.setSelection(search.length());
        }
    }

    private void applyWindow() {
        if (config.is("background", "wallpaper")) {
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER);
            getWindow().setBackgroundDrawable(new ColorDrawable(palette.backgroundWithAlpha(config.num("dim"))));
        } else {
            getWindow().clearFlags(WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER);
            getWindow().setBackgroundDrawable(!palette.glass ? new ColorDrawable(palette.background)
                    : new GridDrawable(palette.background, palette.backgroundEnd, config.bool("glass_grid") ? palette.grid : 0,
                            getResources().getDisplayMetrics().density));
        }
        palette.applyBars(getWindow(), config.bool("fullscreen"));
        String orientation = config.str("orientation");
        setRequestedOrientation(orientation.equals("landscape") ? ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                : orientation.equals("portrait") ? ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                : ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED);
    }

    private TextView text(float sp, int color) {
        TextView view = new TextView(this);
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        view.setTextColor(color);
        return view;
    }

    private void spacer(LinearLayout parent) {
        parent.addView(new View(this), new LinearLayout.LayoutParams(1, 0, 1));
    }

    private void buildHome() {
        View.OnLongClickListener toSettings = new View.OnLongClickListener() {
            @Override public boolean onLongClick(View v) {
                root.stopTracking();
                openSettings();
                return true;
            }
        };
        home.setOnLongClickListener(toSettings);

        boolean centered = config.is("layout", "centered");
        int gravity = config.is("align", "center") ? Gravity.CENTER_HORIZONTAL : Gravity.START;

        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        column.setGravity(gravity);

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.VERTICAL);
        top.setGravity(gravity);
        top.setPadding(dp(12), dp(8), dp(12), dp(8));
        top.setBackground(palette.touch(dp(16)));
        top.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { openClock(); }
        });
        top.setOnLongClickListener(toSettings);
        clock = text(config.num("clock_size"), palette.text);
        clock.setTypeface(Typeface.create("sans-serif-thin", Typeface.NORMAL));
        clock.setIncludeFontPadding(false);
        clock.setSingleLine(true);
        clock.setVisibility(config.bool("show_clock") ? View.VISIBLE : View.GONE);
        top.addView(clock, new LinearLayout.LayoutParams(WRAP, WRAP));
        date = text(18, palette.muted);
        date.setGravity(gravity);
        top.addView(date, new LinearLayout.LayoutParams(WRAP, WRAP));
        boolean anyInfo = config.bool("show_clock") || config.bool("show_date") || config.bool("show_battery");
        top.setVisibility(anyInfo ? View.VISIBLE : View.GONE);

        favoritesBox = new LinearLayout(this);
        favoritesBox.setOrientation(LinearLayout.VERTICAL);
        favoritesBox.setGravity(gravity);
        favoritesBox.setOnLongClickListener(toSettings);
        favoritesScroll = new ScrollView(this);
        favoritesScroll.setVerticalScrollBarEnabled(false);
        favoritesScroll.addView(favoritesBox, new FrameLayout.LayoutParams(MATCH, WRAP));

        if (centered) spacer(column);
        column.addView(top, new LinearLayout.LayoutParams(WRAP, WRAP));
        if (!centered) spacer(column);
        LinearLayout.LayoutParams favoritesParams = new LinearLayout.LayoutParams(MATCH, WRAP);
        favoritesParams.topMargin = dp(24);
        column.addView(favoritesScroll, favoritesParams);
        if (centered) spacer(column);

        // Pie: ayuda del primer uso y botón de apps.
        LinearLayout footer = new LinearLayout(this);
        footer.setOrientation(LinearLayout.VERTICAL);
        footer.setGravity(gravity);
        if (!config.flag("hint_done")) {
            TextView hint = text(14, palette.muted);
            hint.setText(R.string.hint);
            hint.setGravity(gravity);
            hint.setPadding(dp(12), dp(8), dp(12), dp(8));
            footer.addView(hint, new LinearLayout.LayoutParams(WRAP, WRAP));
        }
        if (config.bool("apps_button")) {
            TextView button = text(15, palette.muted);
            button.setText(R.string.all_apps);
            button.setGravity(Gravity.CENTER);
            button.setMinHeight(dp(48));
            button.setPadding(dp(16), 0, dp(16), 0);
            button.setBackground(palette.touch(dp(24)));
            button.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { openDrawer(config.bool("auto_keyboard")); }
            });
            footer.addView(button, new LinearLayout.LayoutParams(WRAP, WRAP));
        }

        // El pie se mide antes que la columna, así nunca lo tapan los favoritos.
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.addView(column, new LinearLayout.LayoutParams(MATCH, 0, 1));
        page.addView(footer, new LinearLayout.LayoutParams(MATCH, WRAP));
        home.addView(page, new FrameLayout.LayoutParams(MATCH, MATCH));
    }

    private void buildDrawer() {
        drawer.setOrientation(LinearLayout.VERTICAL);
        drawer.setClickable(true);
        drawer.setBackgroundColor(config.is("background", "wallpaper")
                ? (palette.drawer & 0xFFFFFF) | 0xF0000000 : palette.drawer);

        LinearLayout bar = new LinearLayout(this);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        search = new EditText(this);
        search.setHint(R.string.search);
        search.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        search.setTextColor(palette.text);
        search.setHintTextColor(palette.muted);
        search.setBackground(null);
        search.setSingleLine(true);
        search.setMinHeight(dp(56));
        search.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        search.setImeOptions(EditorInfo.IME_ACTION_GO | EditorInfo.IME_FLAG_NO_EXTRACT_UI);
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void afterTextChanged(Editable s) { if (drawerOpen) showResults(); }
        });
        search.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            @Override public boolean onEditorAction(TextView v, int action, KeyEvent event) {
                boolean firstPress = event == null
                        || (event.getAction() == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0);
                if (firstPress && drawerOpen && search.length() > 0 && !results.isEmpty()) launch(results.get(0), null);
                return true;
            }
        });
        bar.addView(search, new LinearLayout.LayoutParams(0, WRAP, 1));

        TextView settings = text(15, palette.muted);
        settings.setText(R.string.menu_settings);
        settings.setGravity(Gravity.CENTER);
        settings.setMinHeight(dp(48));
        settings.setPadding(dp(16), 0, dp(16), 0);
        settings.setBackground(palette.touch(dp(24)));
        settings.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { openSettings(); }
        });
        bar.addView(settings, new LinearLayout.LayoutParams(WRAP, WRAP));
        drawer.addView(bar, new LinearLayout.LayoutParams(MATCH, WRAP));

        View line = new View(this);
        line.setBackgroundColor(palette.line);
        drawer.addView(line, new LinearLayout.LayoutParams(MATCH, dp(1)));

        FrameLayout body = new FrameLayout(this);
        grid = new GridView(this);
        int available = getResources().getConfiguration().screenWidthDp - 48;
        grid.setNumColumns(Logic.columns(config.num("cols_drawer"), available, cells.widthDp, 12));
        grid.setStretchMode(GridView.STRETCH_COLUMN_WIDTH);
        grid.setVerticalSpacing(dp(4));
        grid.setClipToPadding(false);
        grid.setPadding(0, dp(12), 0, dp(24));
        grid.setSelector(new ColorDrawable(0));
        grid.setDescendantFocusability(ViewGroup.FOCUS_AFTER_DESCENDANTS);
        grid.setAdapter(adapter);
        body.addView(grid, new FrameLayout.LayoutParams(MATCH, MATCH));
        empty = text(16, palette.muted);
        empty.setText(R.string.no_results);
        empty.setVisibility(View.GONE);
        FrameLayout.LayoutParams emptyParams = new FrameLayout.LayoutParams(WRAP, WRAP, Gravity.CENTER_HORIZONTAL);
        emptyParams.topMargin = dp(64);
        body.addView(empty, emptyParams);
        drawer.addView(body, new LinearLayout.LayoutParams(MATCH, 0, 1));
    }

    // ---- Contenido ----

    private void updateClock() {
        if (dots != null) return;
        Locale locale = Locale.getDefault();
        Date now = new Date();
        clock.setText(DateFormat.format(DateFormat.is24HourFormat(this) ? "HH:mm" : "h:mm", now));
        StringBuilder info = new StringBuilder();
        if (config.bool("show_date")) {
            String day = DateFormat.format(DateFormat.getBestDateTimePattern(locale, "EEEEdMMMM"), now).toString();
            if (!day.isEmpty()) info.append(day.substring(0, 1).toUpperCase(locale)).append(day.substring(1));
        }
        if (config.bool("show_battery") && battery >= 0) {
            if (info.length() > 0) info.append("  ·  ");
            info.append(battery).append(" %");
        }
        date.setText(info);
        date.setVisibility(info.length() > 0 ? View.VISIBLE : View.GONE);
    }

    private void showFavorites() {
        if (dots == null) favoritesBox.removeAllViews();
        if (!repo.loaded) return;
        if (!config.flag("seeded") && !repo.apps.isEmpty()) {
            boolean current = builtRevision == config.revision;
            config.setFlag("seeded");
            if (config.list("favorites").isEmpty()) config.setList("favorites", suggestedFavorites());
            if (current) builtRevision = config.revision;
        }
        if (dots != null) {
            dots.showDock();
            return;
        }
        List<AppItem> favorites = repo.favorites();
        if (favorites.isEmpty()) {
            TextView none = text(15, palette.muted);
            none.setText(R.string.no_favorites);
            none.setPadding(dp(12), dp(12), dp(12), dp(12));
            favoritesBox.addView(none, new LinearLayout.LayoutParams(WRAP, WRAP));
            return;
        }
        boolean centered = config.is("align", "center");
        int available = getResources().getConfiguration().screenWidthDp - 80;
        int columns = Logic.columns(config.num("cols_home"), available, cells.widthDp, 8);
        int cellWidth = dp(Math.min(cells.widthDp, available / (float) columns));
        LinearLayout row = null;
        for (int i = 0; i < favorites.size(); i++) {
            if (i % columns == 0) {
                row = new LinearLayout(this);
                favoritesBox.addView(row, new LinearLayout.LayoutParams(WRAP, WRAP));
            }
            View cell = cells.create(centered);
            cells.bind(cell, favorites.get(i));
            wire(cell, favorites.get(i), true);
            row.addView(cell, new LinearLayout.LayoutParams(cellWidth, WRAP));
        }
    }

    private void showResults() {
        results = repo.search(search.getText().toString());
        adapter.notifyDataSetChanged();
        grid.setSelection(0);
        empty.setVisibility(results.isEmpty() && repo.loaded ? View.VISIBLE : View.GONE);
    }

    private void wire(final View cell, final AppItem app, final boolean onHome) {
        cell.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { launch(app, v); }
        });
        cell.setOnLongClickListener(new View.OnLongClickListener() {
            @Override public boolean onLongClick(View v) {
                root.stopTracking();
                showMenu(v, app, onHome);
                return true;
            }
        });
    }

    private final class ResultsAdapter extends BaseAdapter {
        @Override public int getCount() { return results.size(); }
        @Override public AppItem getItem(int position) { return results.get(position); }
        @Override public long getItemId(int position) { return position; }
        @Override public View getView(int position, View recycled, ViewGroup parent) {
            View cell = recycled != null ? recycled : cells.create(false);
            cells.bind(cell, results.get(position));
            wire(cell, results.get(position), false);
            return cell;
        }
    }

    // ---- Lista de apps ----

    @Override public void wireApp(View view, AppItem app) { wire(view, app, true); }
    @Override public void launchApp(AppItem app, View from) { launch(app, from); }
    @Override public void stopSwipe() { root.stopTracking(); }
    @Override public void configSaved() { builtRevision = config.revision; }

    @Override public void openDrawer(boolean keyboard) {
        if (drawerOpen) return;
        drawerOpen = true;
        search.setText("");
        showResults();
        drawer.animate().cancel();
        home.animate().cancel();
        drawer.setVisibility(View.VISIBLE);
        drawer.setAlpha(0);
        drawer.setTranslationY(dp(32));
        drawer.animate().alpha(1).translationY(0).setDuration(180);
        home.animate().alpha(0).setDuration(120).withEndAction(new Runnable() {
            @Override public void run() { if (drawerOpen) home.setVisibility(View.INVISIBLE); }
        });
        if (keyboard) {
            search.requestFocus();
            search.post(new Runnable() {
                @Override public void run() {
                    if (drawerOpen) inputMethods().showSoftInput(search, InputMethodManager.SHOW_IMPLICIT);
                }
            });
        }
    }

    private void closeDrawer(boolean animate) {
        if (!drawerOpen) return;
        drawerOpen = false;
        inputMethods().hideSoftInputFromWindow(root.getWindowToken(), 0);
        search.clearFocus();
        drawer.animate().cancel();
        home.animate().cancel();
        home.setVisibility(View.VISIBLE);
        if (!animate) {
            home.setAlpha(1);
            drawer.setVisibility(View.GONE);
            return;
        }
        home.animate().alpha(1).setDuration(180).withEndAction(null);
        drawer.animate().alpha(0).translationY(dp(32)).setDuration(140).withEndAction(new Runnable() {
            @Override public void run() { if (!drawerOpen) drawer.setVisibility(View.GONE); }
        });
    }

    private InputMethodManager inputMethods() {
        return (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
    }

    // ---- Acciones ----

    private void launch(AppItem app, View from) {
        Rect bounds = null;
        if (from != null) {
            int[] at = new int[2];
            from.getLocationOnScreen(at);
            bounds = new Rect(at[0], at[1], at[0] + from.getWidth(), at[1] + from.getHeight());
        }
        try {
            repo.launcherApps.startMainActivity(app.component, app.user, bounds, null);
        } catch (RuntimeException e) {
            toast(R.string.launch_failed);
        }
    }

    @Override public void openSettings() {
        config.setFlag("hint_done");
        startActivity(new Intent(this, SettingsActivity.class));
    }

    private void openClock() {
        try {
            startActivity(new Intent(AlarmClock.ACTION_SHOW_ALARMS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (RuntimeException e) {
            toast(R.string.not_available);
        }
    }

    private void toast(int message) { Toast.makeText(this, message, Toast.LENGTH_SHORT).show(); }

    private void showMenu(View anchor, final AppItem app, boolean onHome) {
        PopupMenu popup = new PopupMenu(new ContextThemeWrapper(this, palette.popupTheme), anchor);
        Menu menu = popup.getMenu();
        boolean favorite = config.list("favorites").contains(app.key);
        if (onHome) {
            List<AppItem> shown = repo.favorites();
            int at = shown.indexOf(app);
            if (at > 0) menu.add(0, R.string.move_left, 0, R.string.move_left);
            if (at >= 0 && at < shown.size() - 1) menu.add(0, R.string.move_right, 0, R.string.move_right);
        }
        int pin = favorite ? R.string.remove_home : R.string.add_home;
        menu.add(0, pin, 0, pin);
        menu.add(0, R.string.rename, 0, R.string.rename);
        int hide = config.list("hidden").contains(app.key) ? R.string.unhide : R.string.hide;
        menu.add(0, hide, 0, hide);
        menu.add(0, R.string.app_info, 0, R.string.app_info);
        popup.setOnMenuItemClickListener(new PopupMenu.OnMenuItemClickListener() {
            @Override public boolean onMenuItemClick(MenuItem item) {
                onMenu(item.getItemId(), app);
                return true;
            }
        });
        popup.show();
    }

    private void onMenu(int id, AppItem app) {
        if (id == R.string.move_left || id == R.string.move_right) {
            config.setList("favorites", Logic.move(config.list("favorites"), repo.installedKeys(),
                    app.key, id == R.string.move_left ? -1 : 1));
        } else if (id == R.string.add_home || id == R.string.remove_home) {
            config.toggleIn("favorites", app.key);
        } else if (id == R.string.hide || id == R.string.unhide) {
            config.toggleIn("hidden", app.key);
        } else if (id == R.string.rename) {
            askName(app);
            return;
        } else if (id == R.string.app_info) {
            try {
                repo.launcherApps.startAppDetailsActivity(app.component, app.user, null, null);
            } catch (RuntimeException e) {
                toast(R.string.not_available);
            }
            return;
        }
        refresh();
    }

    /** Repinta el contenido tras un cambio que no afecta a la estructura. */
    private void refresh() {
        builtRevision = config.revision;
        showFavorites();
        if (drawerOpen) {
            int position = grid.getFirstVisiblePosition();
            showResults();
            grid.setSelection(position);
        }
    }

    private void askName(final AppItem app) {
        AlertDialog.Builder builder = new AlertDialog.Builder(this, palette.dialogTheme);
        final EditText input = new EditText(builder.getContext());
        input.setSingleLine(true);
        input.setText(app.name);
        input.setSelection(input.length());
        FrameLayout box = new FrameLayout(builder.getContext());
        box.setPadding(dp(20), dp(12), dp(20), 0);
        box.addView(input);
        builder.setTitle(R.string.rename).setView(box)
                .setPositiveButton(R.string.ok, new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int which) {
                        String name = input.getText().toString().trim();
                        rename(app, name.isEmpty() || name.equals(app.label) ? null : name);
                    }
                })
                .setNeutralButton(R.string.reset, new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int which) { rename(app, null); }
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private void rename(AppItem app, String name) {
        config.rename(app.key, name);
        repo.applyNames();
        refresh();
    }

    /** Primer uso: navegador, correo, calendario, fotos, cámara, tienda y ajustes, si existen. */
    private List<String> suggestedFavorites() {
        Intent[] intents = {
                category(Intent.CATEGORY_APP_BROWSER), category(Intent.CATEGORY_APP_EMAIL),
                category(Intent.CATEGORY_APP_CALENDAR), category(Intent.CATEGORY_APP_GALLERY),
                new Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA),
                category(Intent.CATEGORY_APP_MARKET), new Intent(Settings.ACTION_SETTINGS)
        };
        List<String> out = new ArrayList<>();
        PackageManager pm = getPackageManager();
        for (Intent intent : intents) {
            ResolveInfo found = pm.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY);
            if (found == null || found.activityInfo == null) continue;
            for (AppItem app : repo.apps) {
                if (app.component.getPackageName().equals(found.activityInfo.packageName)) {
                    if (!out.contains(app.key)) out.add(app.key);
                    break;
                }
            }
        }
        return out;
    }

    private static Intent category(String name) {
        return new Intent(Intent.ACTION_MAIN).addCategory(name);
    }
}
