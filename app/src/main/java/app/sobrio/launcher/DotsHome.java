package app.sobrio.launcher;

import android.app.Activity;
import android.app.ActivityOptions;
import android.app.AlertDialog;
import android.appwidget.AppWidgetHost;
import android.appwidget.AppWidgetHostView;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProviderInfo;
import android.content.ContentUris;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.media.AudioManager;
import android.os.Build;
import android.os.Bundle;
import android.provider.AlarmClock;
import android.provider.CalendarContract;
import android.provider.Settings;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/** Inicio con el estilo de puntos: tarjetas, widgets de Android, buscador y dock. */
final class DotsHome implements CardFeed.Listener, CardView.Listener, CardFrame.Listener {
    interface Host {
        void openDrawer(boolean keyboard);
        void openSettings();
        void wireApp(View view, AppItem app);
        void stopSwipe();
        /** Los cambios de tarjetas ya están pintados: no hace falta reconstruir la pantalla. */
        void configSaved();
    }

    static final int HOST_ID = 0x50B;
    static final int BIND = 11, CONFIGURE = 12, CALENDAR = 13;
    static final String[] TYPES = {"clock", "weather", "battery", "message", "agenda", "toggles", "music", "usage", "storage"};
    private static final int MATCH = ViewGroup.LayoutParams.MATCH_PARENT, WRAP = ViewGroup.LayoutParams.WRAP_CONTENT;

    private final Activity activity;
    private final Host host;
    private final Config config;
    private final AppRepo repo;
    private final Palette palette;
    private final CardFeed feed;
    private final CardArt art;
    private final AppWidgetHost widgetHost;
    private final AppWidgetManager widgets;

    final LinearLayout view;
    private final ScrollView scroll;
    private final CardBoard board;
    private final LinearLayout footer, dock;
    private final View searchPill;
    private final HorizontalScrollView dockScroll, tools;
    private List<Logic.Card> cards;
    private String selected;
    private boolean started;

    DotsHome(Activity activity, Host host, Config config, AppRepo repo, Palette palette, AppWidgetHost widgetHost) {
        this.activity = activity;
        this.host = host;
        this.config = config;
        this.repo = repo;
        this.palette = palette;
        this.widgetHost = widgetHost;
        widgets = AppWidgetManager.getInstance(activity);
        feed = CardFeed.get(activity);
        art = new CardArt(palette.card, 0xFFF2F3F4, 0xFFA3A7AB, 0xFFE4E5E7, 0xFF17181A, palette.text, palette.accent);
        cards = Logic.parseCards(config.str("cards"));

        view = new LinearLayout(activity);
        view.setOrientation(LinearLayout.VERTICAL);
        View.OnLongClickListener background = new View.OnLongClickListener() {
            @Override public boolean onLongClick(View v) {
                DotsHome.this.host.stopSwipe();
                backgroundMenu();
                return true;
            }
        };
        View.OnClickListener finish = new View.OnClickListener() {
            @Override public void onClick(View v) { stopEditing(); }
        };

        int room = activity.getResources().getConfiguration().screenWidthDp - 64;
        board = new CardBoard(activity, Logic.cardColumns(config.num("card_cols"), room), dp(16));
        board.setOnLongClickListener(background);
        board.setOnClickListener(finish);
        board.setSoundEffectsEnabled(false);
        scroll = new ScrollView(activity);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setFillViewport(true);
        scroll.addView(board, new FrameLayout.LayoutParams(MATCH, WRAP));
        view.addView(scroll, new LinearLayout.LayoutParams(MATCH, 0, 1));

        footer = new LinearLayout(activity);
        footer.setOrientation(LinearLayout.VERTICAL);
        footer.setGravity(Gravity.CENTER_HORIZONTAL);
        footer.setPadding(0, dp(12), 0, 0);
        searchPill = pill(R.string.search_pill, new Runnable() {
            @Override public void run() { DotsHome.this.host.openDrawer(true); }
        });
        footer.addView(searchPill, new LinearLayout.LayoutParams(WRAP, WRAP));

        dock = new LinearLayout(activity);
        dock.setGravity(Gravity.CENTER_VERTICAL);
        dock.setPadding(dp(14), dp(10), dp(14), dp(10));
        dock.setBackground(shape(palette.line, 48));
        dockScroll = new HorizontalScrollView(activity);
        dockScroll.setHorizontalScrollBarEnabled(false);
        dockScroll.addView(dock);
        LinearLayout.LayoutParams dockParams = new LinearLayout.LayoutParams(WRAP, WRAP);
        dockParams.topMargin = dp(8);
        footer.addView(dockScroll, dockParams);

        tools = buildTools();
        tools.setVisibility(View.GONE);
        footer.addView(tools, new LinearLayout.LayoutParams(WRAP, WRAP));
        view.addView(footer, new LinearLayout.LayoutParams(MATCH, WRAP));

        for (Logic.Card card : cards) addFrame(card);
        board.setCards(cards);
        showDock();
    }

    private int dp(float value) { return Math.round(value * activity.getResources().getDisplayMetrics().density); }

    private GradientDrawable shape(int color, int radius) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(color);
        shape.setCornerRadius(dp(radius));
        return shape;
    }

    private View pill(int label, final Runnable run) {
        TextView button = new TextView(activity);
        button.setText(activity.getString(label).toUpperCase(Locale.getDefault()));
        button.setTypeface(Typeface.MONOSPACE);
        button.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        button.setLetterSpacing(0.06f);
        button.setTextColor(0xFFF2F3F4);
        button.setGravity(Gravity.CENTER);
        button.setMinHeight(dp(44));
        button.setMinWidth(dp(52));
        button.setPadding(dp(18), 0, dp(18), 0);
        button.setBackground(shape(palette.card, 22));
        button.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { run.run(); }
        });
        return button;
    }

    // ---- Ciclo ----

    void start() {
        started = true;
        feed.start(this, cards);
        try {
            widgetHost.startListening();
        } catch (RuntimeException ignored) {
            // Algún proveedor devolvió datos demasiado grandes; el resto sigue funcionando.
        }
    }

    void stop() {
        if (!started) return;
        started = false;
        stopEditing();
        feed.stop();
        try {
            widgetHost.stopListening();
        } catch (RuntimeException ignored) {
            // El servicio de widgets ya no estaba conectado.
        }
    }

    void resumed() { if (started) feed.resumed(); }
    void minute() { if (started) feed.minute(); }
    void battery(int percent, int status) { feed.battery(percent, status); }

    @Override public void onCardChanged(String type) {
        CardFrame frame = board.frame(type);
        if (frame == null || frame.getChildCount() == 0) return;
        View card = frame.getChildAt(0);
        card.setContentDescription(describe(type));
        card.invalidate();
    }

    private String describe(String type) {
        CardData d = feed.data;
        String title = activity.getString(titleOf(type));
        switch (type) {
            case "clock": return d.time + ", " + d.weekday + " " + d.day;
            case "battery": return title + " " + d.battery + " %, " + d.batteryState;
            case "weather": return d.weatherReady ? title + ": " + d.temperature + ", " + d.sky + ", " + d.city : d.weatherHint;
            case "message": return d.hello + ". " + d.phrase;
            case "usage": return title + ": " + (d.usageDays.length == 0 ? d.usageHint : d.usageToday);
            case "storage": return title + ": " + d.storageUsed + " %. " + d.storageDetail;
            case "agenda":
                StringBuilder s = new StringBuilder(d.agendaTitle);
                for (CardData.Event e : d.events) s.append(". ").append(e.time).append(' ').append(e.title);
                return d.events.isEmpty() ? s + ". " + d.agendaHint : s.toString();
            default: return title;
        }
    }

    static int titleOf(String type) {
        switch (type) {
            case "clock": return R.string.show_clock;
            case "weather": return R.string.card_weather;
            case "battery": return R.string.card_battery;
            case "message": return R.string.card_message;
            case "agenda": return R.string.card_agenda;
            case "toggles": return R.string.card_toggles;
            case "music": return R.string.card_music;
            case "usage": return R.string.card_usage;
            default: return R.string.card_storage;
        }
    }

    // ---- Dock ----

    void showDock() {
        dock.removeAllViews();
        List<AppItem> favorites = repo.favorites();
        boolean editing = selected != null;
        dockScroll.setVisibility(favorites.isEmpty() || editing ? View.GONE : View.VISIBLE);
        int icon = dp(config.num("icon_size")), pad = dp(8);
        boolean mono = config.bool("mono_icons");
        for (int i = 0; i < favorites.size(); i++) {
            ImageView button = new ImageView(activity);
            button.setPadding(pad, 0, pad, 0);
            button.setContentDescription(favorites.get(i).name);
            button.setBackground(palette.touch(icon / 2));
            repo.loadIcon(favorites.get(i), button, icon, !mono ? AppRepo.NORMAL : i % 2 == 0 ? AppRepo.LIGHT : AppRepo.DARK);
            host.wireApp(button, favorites.get(i));
            dock.addView(button, new LinearLayout.LayoutParams(icon + 2 * pad, icon));
        }
    }

    // ---- Tarjetas y widgets ----

    private void addFrame(Logic.Card card) {
        CardFrame frame = new CardFrame(activity, card.type, this);
        View content;
        if (card.widgetId() >= 0) {
            content = widgetView(card.widgetId());
        } else {
            content = new CardView(activity, card.type, art, feed.data, this);
            content.setContentDescription(describe(card.type));
        }
        frame.addView(content, new FrameLayout.LayoutParams(MATCH, MATCH));
        frame.setEditing(selected != null);
        board.addView(frame);
    }

    private View widgetView(int id) {
        AppWidgetProviderInfo info = widgets.getAppWidgetInfo(id);
        if (info != null) {
            try {
                AppWidgetHostView widget = widgetHost.createView(activity, id, info);
                widget.setAppWidget(id, info);
                return widget;
            } catch (RuntimeException e) {
                android.util.Log.w("Sobrio", "Widget no disponible", e);
            }
        }
        TextView missing = new TextView(activity);
        missing.setText(R.string.widget_missing);
        missing.setTextColor(0xFFA3A7AB);
        missing.setGravity(Gravity.CENTER);
        missing.setPadding(dp(16), dp(16), dp(16), dp(16));
        missing.setBackground(shape(palette.card, 20));
        return missing;
    }

    private void save() {
        config.set("cards", Logic.formatCards(cards));
        host.configSaved();
        board.setCards(cards);
        if (started) feed.start(this, cards);
    }

    private void addCard(Logic.Card card) {
        cards.add(card);
        addFrame(card);
        save();
        select(card.type);
        scroll.post(new Runnable() {
            @Override public void run() {
                CardFrame frame = selected == null ? null : board.frame(selected);
                if (frame != null) scroll.smoothScrollTo(0, Math.max(0, frame.getTop() - dp(24)));
            }
        });
    }

    private Logic.Card card(String key) {
        for (Logic.Card card : cards) if (card.type.equals(key)) return card;
        return null;
    }

    // ---- Edición ----

    boolean isEditing() { return selected != null; }

    @Override public void onHold(String key) {
        host.stopSwipe();
        view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
        select(key);
    }

    @Override public void onSelect(String key) { select(key); }

    private void select(String key) {
        selected = key;
        for (int i = 0; i < board.getChildCount(); i++) {
            CardFrame frame = (CardFrame) board.getChildAt(i);
            frame.setEditing(true);
            boolean current = frame.key.equals(key);
            frame.setAlpha(current ? 1 : 0.6f);
            GradientDrawable outline = null;
            if (current) {
                outline = new GradientDrawable();
                outline.setCornerRadius(dp(20));
                outline.setStroke(dp(3), palette.accent);
            }
            frame.setForeground(outline);
        }
        searchPill.setVisibility(View.GONE);
        dockScroll.setVisibility(View.GONE);
        tools.setVisibility(View.VISIBLE);
    }

    void stopEditing() {
        if (selected == null) return;
        selected = null;
        for (int i = 0; i < board.getChildCount(); i++) {
            CardFrame frame = (CardFrame) board.getChildAt(i);
            frame.setEditing(false);
            frame.setAlpha(1);
            frame.setForeground(null);
        }
        tools.setVisibility(View.GONE);
        searchPill.setVisibility(View.VISIBLE);
        showDock();
    }

    private HorizontalScrollView buildTools() {
        LinearLayout row = new LinearLayout(activity);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(8), 0, dp(8));
        tool(row, "◀", R.string.move_left, new Runnable() { @Override public void run() { move(-1); } });
        tool(row, "▶", R.string.move_right, new Runnable() { @Override public void run() { move(1); } });
        tool(row, "−", R.string.shorter, new Runnable() { @Override public void run() { resize(-20); } });
        tool(row, "+", R.string.taller, new Runnable() { @Override public void run() { resize(20); } });
        tool(row, "↔", R.string.wider, new Runnable() { @Override public void run() { widen(); } });
        tool(row, null, R.string.remove, new Runnable() { @Override public void run() { removeSelected(); } });
        tool(row, null, R.string.done, new Runnable() { @Override public void run() { stopEditing(); } });
        HorizontalScrollView holder = new HorizontalScrollView(activity);
        holder.setHorizontalScrollBarEnabled(false);
        holder.addView(row);
        return holder;
    }

    private void tool(LinearLayout row, String symbol, int label, Runnable run) {
        TextView button = (TextView) pill(label, run);
        if (symbol != null) button.setText(symbol);
        button.setContentDescription(activity.getString(label));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(WRAP, dp(48));
        params.setMargins(dp(4), 0, dp(4), 0);
        row.addView(button, params);
    }

    private void move(int step) {
        Logic.Card card = card(selected);
        int from = cards.indexOf(card), to = from + step;
        if (card == null || to < 0 || to >= cards.size()) return;
        Collections.swap(cards, from, to);
        save();
    }

    private void resize(int delta) {
        Logic.Card card = card(selected);
        if (card == null) return;
        card.height = Math.max(Logic.MIN_CARD, Math.min(Logic.MAX_CARD, card.height + delta));
        save();
    }

    private void widen() {
        Logic.Card card = card(selected);
        if (card == null) return;
        int columns = Logic.cardColumns(config.num("card_cols"), activity.getResources().getConfiguration().screenWidthDp - 64);
        card.span = card.span >= columns ? 1 : card.span + 1;
        save();
    }

    private void removeSelected() {
        Logic.Card card = card(selected);
        if (card == null) return;
        stopEditing();
        cards.remove(card);
        board.removeView(board.frame(card.type));
        if (card.widgetId() >= 0) widgetHost.deleteAppWidgetId(card.widgetId());
        save();
    }

    // ---- Menús ----

    private AlertDialog.Builder dialog(int title) {
        return new AlertDialog.Builder(activity, palette.dialogTheme).setTitle(title);
    }

    private void backgroundMenu() {
        String[] items = {activity.getString(R.string.add_card), activity.getString(R.string.add_widget),
                activity.getString(R.string.edit_cards), activity.getString(R.string.settings)};
        new AlertDialog.Builder(activity, palette.dialogTheme).setItems(items, new DialogInterface.OnClickListener() {
            @Override public void onClick(DialogInterface d, int which) {
                if (which == 0) pickCard();
                else if (which == 1) pickWidget();
                else if (which == 2 && !cards.isEmpty()) select(cards.get(0).type);
                else if (which == 3) host.openSettings();
            }
        }).show();
    }

    private void pickCard() {
        final List<String> free = new ArrayList<>();
        for (String type : TYPES) if (card(type) == null) free.add(type);
        if (free.isEmpty()) {
            toast(R.string.all_cards_used);
            return;
        }
        String[] names = new String[free.size()];
        for (int i = 0; i < names.length; i++) names[i] = activity.getString(titleOf(free.get(i)));
        dialog(R.string.add_card).setItems(names, new DialogInterface.OnClickListener() {
            @Override public void onClick(DialogInterface d, int which) {
                addCard(new Logic.Card(free.get(which), 1, CardArt.height(free.get(which))));
            }
        }).show();
    }

    private void pickWidget() {
        final List<AppWidgetProviderInfo> found = new ArrayList<>();
        final List<String[]> rows = new ArrayList<>();
        for (AppWidgetProviderInfo info : widgets.getInstalledProviders()) {
            if ((info.widgetCategory & AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN) == 0) continue;
            String app = info.provider.getPackageName();
            for (AppItem item : repo.apps) {
                if (item.component.getPackageName().equals(app)) {
                    app = item.name;
                    break;
                }
            }
            rows.add(new String[]{app + " · " + info.loadLabel(activity.getPackageManager()), String.valueOf(found.size())});
            found.add(info);
        }
        if (rows.isEmpty()) {
            toast(R.string.no_widgets);
            return;
        }
        Collections.sort(rows, new Comparator<String[]>() {
            @Override public int compare(String[] a, String[] b) { return a[0].compareToIgnoreCase(b[0]); }
        });
        String[] names = new String[rows.size()];
        for (int i = 0; i < names.length; i++) names[i] = rows.get(i)[0];
        dialog(R.string.add_widget).setItems(names, new DialogInterface.OnClickListener() {
            @Override public void onClick(DialogInterface d, int which) {
                bind(found.get(Integer.parseInt(rows.get(which)[1])));
            }
        }).show();
    }

    // Añadir un widget: reservar número -> permiso de Android -> pantalla de configuración -> colocar.

    private void bind(AppWidgetProviderInfo info) {
        dropPending();
        int id = widgetHost.allocateAppWidgetId();
        config.setRaw("pending_widget", String.valueOf(id));
        boolean allowed = false;
        try {
            allowed = widgets.bindAppWidgetIdIfAllowed(id, info.getProfile(), info.provider, null);
        } catch (RuntimeException e) {
            android.util.Log.w("Sobrio", "Vincular widget", e);
        }
        if (allowed) {
            configure(id);
            return;
        }
        Intent ask = new Intent(AppWidgetManager.ACTION_APPWIDGET_BIND)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, info.provider)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER_PROFILE, info.getProfile());
        try {
            activity.startActivityForResult(ask, BIND);
        } catch (RuntimeException e) {
            dropPending();
            toast(R.string.not_available);
        }
    }

    /** Android 14 exige autorizar de forma expresa que se abra la pantalla de configuración. */
    private static Bundle launchOptions() {
        if (Build.VERSION.SDK_INT < 34) return null;
        try {
            ActivityOptions options = ActivityOptions.makeBasic();
            ActivityOptions.class.getMethod("setPendingIntentBackgroundActivityStartMode", int.class).invoke(options, 1);
            return options.toBundle();
        } catch (ReflectiveOperationException | RuntimeException e) {
            return null;
        }
    }

    private void configure(int id) {
        AppWidgetProviderInfo info = widgets.getAppWidgetInfo(id);
        if (info == null) {
            dropPending();
            toast(R.string.widget_missing);
        } else if (info.configure == null) {
            place(id, info);
        } else {
            try {
                widgetHost.startAppWidgetConfigureActivityForResult(activity, id, 0, CONFIGURE, launchOptions());
            } catch (RuntimeException e) {
                place(id, info);
            }
        }
    }

    private void place(int id, AppWidgetProviderInfo info) {
        config.setRaw("pending_widget", "");
        float density = activity.getResources().getDisplayMetrics().density;
        float columnDp = Math.max(1, board.getWidth()) / density;
        int columns = Logic.cardColumns(config.num("card_cols"), activity.getResources().getConfiguration().screenWidthDp - 64);
        columnDp = (columnDp - 16 * (columns - 1)) / columns;
        float wDp = info.minWidth / density, hDp = info.minHeight / density;
        int span = columnDp < 40 || wDp <= columnDp + 24 ? 1 : 2;
        int height = columnDp < 40 ? 160 : Math.round(Math.max(90, hDp) * CardArt.WIDTH / columnDp);
        addCard(new Logic.Card("widget#" + id, Math.min(span, columns), height));
    }

    private int pending() {
        try {
            return Integer.parseInt(config.raw("pending_widget"));
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    private void dropPending() {
        if (pending() >= 0) widgetHost.deleteAppWidgetId(pending());
        config.setRaw("pending_widget", "");
    }

    void onResult(int request, boolean ok) {
        int id = pending();
        if (id < 0) return;
        AppWidgetProviderInfo info = widgets.getAppWidgetInfo(id);
        if (!ok || info == null) dropPending();
        else if (request == BIND) configure(id);
        else place(id, info);
    }

    // ---- Toques en las tarjetas ----

    private void toast(int message) { Toast.makeText(activity, message, Toast.LENGTH_SHORT).show(); }

    /** Abre el primero de los destinos que exista en esta tablet. */
    private void open(Intent... options) {
        for (Intent intent : options) {
            try {
                activity.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                return;
            } catch (RuntimeException ignored) {
                // Se prueba el siguiente.
            }
        }
        toast(R.string.not_available);
    }

    @Override public void onCardTap(String type, String zone) {
        switch (type) {
            case "clock":
                open(new Intent(AlarmClock.ACTION_SHOW_ALARMS));
                break;
            case "weather":
                if (config.str("city").isEmpty()) askCity(activity, palette, new Runnable() {
                    @Override public void run() { cityChanged(); }
                });
                else feed.weather(true);
                break;
            case "battery":
                open(new Intent(Intent.ACTION_POWER_USAGE_SUMMARY), new Intent(Settings.ACTION_SETTINGS));
                break;
            case "message":
                askText(activity, palette, R.string.phrase, "phrase", new Runnable() {
                    @Override public void run() {
                        host.configSaved();
                        feed.resumed();
                    }
                });
                break;
            case "agenda":
                agendaTap(zone);
                break;
            case "usage":
                if (feed.canReadUsage()) open(new Intent().setClassName("com.google.android.apps.wellbeing",
                        "com.google.android.apps.wellbeing.settings.TopLevelSettingsActivity"), new Intent(Settings.ACTION_SETTINGS));
                else dialog(R.string.card_usage).setMessage(R.string.usage_why)
                        .setNegativeButton(R.string.cancel, null)
                        .setPositiveButton(R.string.continue_, new DialogInterface.OnClickListener() {
                            @Override public void onClick(DialogInterface d, int which) {
                                open(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS));
                            }
                        }).show();
                break;
            case "storage":
                open(new Intent(Settings.ACTION_INTERNAL_STORAGE_SETTINGS), new Intent(Settings.ACTION_SETTINGS));
                break;
            case "music":
                if (zone.equals("music_prev")) mediaKey(KeyEvent.KEYCODE_MEDIA_PREVIOUS);
                else if (zone.equals("music_play")) mediaKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE);
                else if (zone.equals("music_next")) mediaKey(KeyEvent.KEYCODE_MEDIA_NEXT);
                else open(Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_MUSIC));
                break;
            case "toggles":
                toggleTap(zone);
                break;
            default:
        }
    }

    private void cityChanged() {
        host.configSaved();
        feed.weather(true);
    }

    private void mediaKey(int code) {
        AudioManager audio = (AudioManager) activity.getSystemService(Context.AUDIO_SERVICE);
        audio.dispatchMediaKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, code));
        audio.dispatchMediaKeyEvent(new KeyEvent(KeyEvent.ACTION_UP, code));
        feed.musicSoon();
    }

    private void toggleTap(String zone) {
        // Desde Android 10 una app no puede encender el Wi-Fi: se abre el panel del sistema.
        switch (zone) {
            case "toggle:wifi":
                open(new Intent("android.settings.panel.action.WIFI"), new Intent(Settings.ACTION_WIFI_SETTINGS));
                break;
            case "toggle:bluetooth":
                open(new Intent(Settings.ACTION_BLUETOOTH_SETTINGS));
                break;
            case "toggle:torch":
                if (!feed.toggleTorch()) toast(R.string.no_torch);
                break;
            case "toggle:location":
                open(new Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS));
                break;
            case "toggle:volume":
                ((AudioManager) activity.getSystemService(Context.AUDIO_SERVICE)).adjustStreamVolume(
                        AudioManager.STREAM_MUSIC, AudioManager.ADJUST_SAME, AudioManager.FLAG_SHOW_UI);
                break;
            case "toggle:rotation":
                open(new Intent("android.settings.AUTO_ROTATE_SETTINGS"), new Intent(Settings.ACTION_DISPLAY_SETTINGS));
                break;
            default:
        }
    }

    private void agendaTap(String zone) {
        if (zone.equals("event_new")) {
            open(new Intent(Intent.ACTION_INSERT, CalendarContract.Events.CONTENT_URI));
        } else if (!feed.canReadCalendar()) {
            if (config.flag("asked_calendar")
                    && !activity.shouldShowRequestPermissionRationale(android.Manifest.permission.READ_CALENDAR)) {
                // Android ya no vuelve a preguntar tras dos negativas: se abre la ficha de permisos.
                open(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        android.net.Uri.fromParts("package", activity.getPackageName(), null)));
                return;
            }
            activity.requestPermissions(new String[]{android.Manifest.permission.READ_CALENDAR}, CALENDAR);
        } else {
            Intent calendar = Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_CALENDAR);
            int index = zone.startsWith("event:") ? Integer.parseInt(zone.substring(6)) : -1;
            if (index >= 0 && index < feed.data.events.size()) {
                CardData.Event event = feed.data.events.get(index);
                open(new Intent(Intent.ACTION_VIEW, ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, event.id))
                        .putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, event.begin)
                        .putExtra(CalendarContract.EXTRA_EVENT_END_TIME, event.end), calendar);
            } else {
                open(calendar);
            }
        }
    }

    void onCalendarAnswer() {
        config.setFlag("asked_calendar");
        host.configSaved();
        feed.agenda();
    }

    // ---- Diálogos que también usa la pantalla de ajustes ----

    private static EditText input(AlertDialog.Builder builder, Activity activity, String value) {
        float density = activity.getResources().getDisplayMetrics().density;
        EditText input = new EditText(builder.getContext());
        input.setSingleLine(true);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        input.setText(value);
        input.setSelection(input.length());
        FrameLayout box = new FrameLayout(builder.getContext());
        box.setPadding(Math.round(20 * density), Math.round(12 * density), Math.round(20 * density), 0);
        box.addView(input);
        builder.setView(box);
        return input;
    }

    static void askText(Activity activity, Palette palette, int title, final String key, final Runnable saved) {
        AlertDialog.Builder builder = new AlertDialog.Builder(activity, palette.dialogTheme).setTitle(title);
        final Config config = Config.get(activity);
        final EditText input = input(builder, activity, config.str(key));
        builder.setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.ok, new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int which) {
                        config.set(key, input.getText().toString().trim());
                        saved.run();
                    }
                }).show();
    }

    static void askCity(final Activity activity, final Palette palette, final Runnable saved) {
        AlertDialog.Builder builder = new AlertDialog.Builder(activity, palette.dialogTheme).setTitle(R.string.city);
        final EditText input = input(builder, activity, "");
        input.setHint(R.string.city_hint);
        builder.setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.search_pill, new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int which) {
                        String query = input.getText().toString().trim();
                        if (query.length() < 2) return;
                        CardFeed.get(activity).searchPlaces(query, new CardFeed.PlacesCallback() {
                            @Override public void onPlaces(List<CardFeed.Place> places) {
                                if (!activity.isFinishing() && !activity.isDestroyed()) chooseCity(activity, palette, places, saved);
                            }
                        });
                    }
                }).show();
    }

    private static void chooseCity(final Activity activity, Palette palette, final List<CardFeed.Place> places, final Runnable saved) {
        if (places == null || places.isEmpty()) {
            Toast.makeText(activity, places == null ? R.string.weather_failed : R.string.city_none, Toast.LENGTH_LONG).show();
            return;
        }
        String[] names = new String[places.size()];
        for (int i = 0; i < names.length; i++) names[i] = places.get(i).label;
        new AlertDialog.Builder(activity, palette.dialogTheme).setTitle(R.string.city)
                .setItems(names, new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int which) {
                        Config.get(activity).set("city", places.get(which).saved);
                        saved.run();
                    }
                }).setNegativeButton(R.string.cancel, null).show();
    }
}
