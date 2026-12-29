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
import android.graphics.Bitmap;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.Outline;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.media.AudioManager;
import android.net.Uri;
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
import android.view.ViewOutlineProvider;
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
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Inicio con tarjetas (estilos de puntos y de cristal): páginas, widgets de Android, fotos, apps y dock. */
final class CardHome implements CardFeed.Listener, CardView.Listener, CardFrame.Listener {
    interface Host {
        void openDrawer(boolean keyboard);
        void openSettings();
        void wireApp(View view, AppItem app);
        void launchApp(AppItem app, View from);
        void stopSwipe();
        /** Los cambios de tarjetas ya están pintados: no hace falta reconstruir la pantalla. */
        void configSaved();
    }

    static final int HOST_ID = 0x50B;
    static final int BIND = 11, CONFIGURE = 12, CALENDAR = 13, PHOTO = 14;
    static final String[] TYPES = {"clock", "weather", "battery", "message", "agenda", "toggles", "music", "usage", "storage"};
    private static final String[] GLASS_TYPES = {"clock", "time", "weather", "calendar", "battery", "message", "agenda", "toggles", "music", "usage", "storage"};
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
    private final boolean glass;
    private final String cardsKey;
    private final int columns;
    private final FrameLayout pager;
    private final List<ScrollView> scrolls = new ArrayList<>();
    private final List<CardBoard> boards = new ArrayList<>();
    private final Map<String, CardFrame> frames = new HashMap<>();
    private final View.OnLongClickListener background;
    private final View.OnClickListener finish;
    private final LinearLayout indicator;
    private final Cells tiles;
    private int page;
    private View changePhoto;
    private final LinearLayout footer, dock;
    private final View searchPill;
    private final HorizontalScrollView dockScroll;
    private final HorizontalScrollView tools;
    private List<Logic.Card> cards;
    private String selected;
    private boolean started;

    CardHome(Activity activity, Host host, Config config, AppRepo repo, Palette palette, AppWidgetHost widgetHost) {
        this.activity = activity;
        this.host = host;
        this.config = config;
        this.repo = repo;
        this.palette = palette;
        this.widgetHost = widgetHost;
        widgets = AppWidgetManager.getInstance(activity);
        feed = CardFeed.get(activity);
        glass = palette.glass;
        cardsKey = glass ? "glass_cards" : "cards";
        tiles = new Cells(activity, config, palette, repo);
        art = glass ? new GlassArt(palette.dark, palette.accent) : new CardArt(palette.card, 0xFFF2F3F4, 0xFFA3A7AB, 0xFFE4E5E7, 0xFF17181A, palette.text, palette.accent);
        cards = Logic.parseCards(config.str(cardsKey));

        view = new LinearLayout(activity);
        view.setOrientation(LinearLayout.VERTICAL);
        background = new View.OnLongClickListener() {
            @Override public boolean onLongClick(View v) {
                CardHome.this.host.stopSwipe();
                backgroundMenu();
                return true;
            }
        };
        finish = new View.OnClickListener() {
            @Override public void onClick(View v) { stopEditing(); }
        };

        int room = activity.getResources().getConfiguration().screenWidthDp - 64;
        columns = glass ? Logic.glassColumns(room, config.num("glass_cell"), 16) : Logic.cardColumns(config.num("card_cols"), room);
        pager = new FrameLayout(activity);
        view.addView(pager, new LinearLayout.LayoutParams(MATCH, 0, 1));

        footer = new LinearLayout(activity);
        footer.setOrientation(LinearLayout.VERTICAL);
        footer.setGravity(Gravity.CENTER_HORIZONTAL);
        footer.setPadding(0, dp(12), 0, 0);
        indicator = new LinearLayout(activity);
        footer.addView(indicator, new LinearLayout.LayoutParams(WRAP, WRAP));
        searchPill = glass ? chevron() : pill(R.string.search_pill, new Runnable() {
            @Override public void run() { CardHome.this.host.openDrawer(true); }
        });
        footer.addView(searchPill, new LinearLayout.LayoutParams(glass ? dp(72) : WRAP, glass ? dp(40) : WRAP));

        dock = new LinearLayout(activity);
        dock.setGravity(Gravity.CENTER_VERTICAL);
        dock.setPadding(dp(14), dp(10), dp(14), dp(10));
        if (glass) {
            GradientDrawable plate = shape(palette.dark ? 0x4DDCE8F5 : 0x73FFFFFF, 26);
            plate.setStroke(Math.max(1, dp(0.8f)), palette.dark ? 0x40E8F1FA : 0x99FFFFFF);
            dock.setBackground(plate);
        } else {
            dock.setBackground(shape(palette.line, 48));
        }
        dockScroll = new HorizontalScrollView(activity);
        dockScroll.setHorizontalScrollBarEnabled(false);
        dockScroll.addView(dock);
        LinearLayout.LayoutParams dockParams = new LinearLayout.LayoutParams(WRAP, WRAP);
        dockParams.topMargin = dp(glass ? 2 : 8);
        footer.addView(dockScroll, dockParams);

        tools = buildTools();
        tools.setVisibility(View.GONE);
        footer.addView(tools, new LinearLayout.LayoutParams(WRAP, WRAP));
        view.addView(footer, new LinearLayout.LayoutParams(MATCH, WRAP));

        layoutPages();
        showDock();
    }

    private View chevron() {
        ImageView button = new ImageView(activity);
        button.setImageResource(R.drawable.ic_up);
        button.setColorFilter(palette.text);
        button.setScaleType(ImageView.ScaleType.CENTER);
        button.setBackground(palette.touch(dp(20)));
        button.setContentDescription(activity.getString(R.string.all_apps));
        button.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { host.openDrawer(config.bool("auto_keyboard")); }
        });
        return button;
    }

    // ---- Páginas ----

    /** Coloca cada tarjeta en el tablero de su página, reutilizando las vistas que ya existen. */
    private void layoutPages() {
        List<List<Logic.Card>> pages = Logic.pages(cards);
        while (boards.size() < pages.size()) addBoard();
        List<String> used = new ArrayList<>();
        for (int i = 0; i < pages.size(); i++) {
            CardBoard board = boards.get(i);
            for (Logic.Card card : pages.get(i)) {
                used.add(card.type);
                CardFrame frame = frames.get(card.type);
                if (frame == null) {
                    frame = newFrame(card);
                    frames.put(card.type, frame);
                }
                if (frame.getParent() != board) {
                    if (frame.getParent() != null) ((ViewGroup) frame.getParent()).removeView(frame);
                    board.addView(frame);
                }
            }
            board.setCards(pages.get(i));
        }
        for (String key : new ArrayList<>(frames.keySet())) {
            if (used.contains(key)) continue;
            CardFrame gone = frames.remove(key);
            if (gone.getParent() != null) ((ViewGroup) gone.getParent()).removeView(gone);
        }
        while (boards.size() > pages.size()) {
            boards.remove(boards.size() - 1);
            pager.removeView(scrolls.remove(scrolls.size() - 1));
        }
        showPage(Math.min(page, boards.size() - 1), false);
    }

    private void addBoard() {
        CardBoard board = new CardBoard(activity, columns, dp(16), glass ? dp(config.num("glass_cell")) : 0);
        board.setOnLongClickListener(background);
        board.setOnClickListener(finish);
        board.setSoundEffectsEnabled(false);
        ScrollView scroll = new ScrollView(activity);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setFillViewport(true);
        scroll.addView(board, new FrameLayout.LayoutParams(MATCH, WRAP));
        pager.addView(scroll, new FrameLayout.LayoutParams(MATCH, MATCH));
        boards.add(board);
        scrolls.add(scroll);
    }

    int page() { return page; }
    void restorePage(int saved) { showPage(Math.max(0, Math.min(saved, boards.size() - 1)), false); }

    /** @return false si no hay otra página en esa dirección. */
    boolean swipePage(boolean next) {
        int to = page + (next ? 1 : -1);
        if (to < 0 || to >= boards.size()) return false;
        showPage(to, true);
        return true;
    }

    private void showPage(int to, boolean animate) {
        int from = page;
        page = to;
        for (int i = 0; i < scrolls.size(); i++) {
            final ScrollView scroll = scrolls.get(i);
            scroll.animate().cancel();
            scroll.setTranslationX(0);
            scroll.setAlpha(1);
            // Las páginas ocultas no se miden ni se dibujan.
            scroll.setVisibility(i == to ? View.VISIBLE : View.GONE);
        }
        if (animate && from != to) {
            ScrollView shown = scrolls.get(to);
            shown.setTranslationX((to > from ? 1 : -1) * dp(120));
            shown.setAlpha(0);
            shown.animate().translationX(0).alpha(1).setDuration(200);
        }
        indicator.removeAllViews();
        for (int i = 0; boards.size() > 1 && i < boards.size(); i++) {
            View dot = new View(activity);
            dot.setBackground(shape(i == page ? palette.text : palette.line, 4));
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(dp(i == page ? 16 : 7), dp(7));
            params.setMargins(dp(3), 0, dp(3), dp(glass ? 0 : 8));
            indicator.addView(dot, params);
        }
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
        feed.start(this, cards, glass);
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
        CardFrame frame = frames.get(type);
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
            case "time": return d.time + ", " + d.shortDate;
            case "calendar": return d.monthTitle + ", " + d.shortDate;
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
            case "time": return R.string.card_time;
            case "calendar": return R.string.card_calendar;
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
        bindApps();
        List<AppItem> favorites = repo.favorites();
        boolean editing = selected != null;
        dockScroll.setVisibility(favorites.isEmpty() || editing || !config.bool("show_dock") ? View.GONE : View.VISIBLE);
        int icon = dp(config.num("icon_size")), pad = dp(8);
        boolean mono = config.bool("mono_icons");
        for (int i = 0; i < favorites.size(); i++) {
            ImageView button = new ImageView(activity);
            button.setPadding(pad, 0, pad, 0);
            button.setContentDescription(favorites.get(i).name);
            button.setBackground(palette.touch(glass ? dp(16) : icon / 2));
            repo.loadIcon(favorites.get(i), button, icon, !mono ? AppRepo.NORMAL
                    : glass ? palette.dark ? AppRepo.GLASS : AppRepo.GLASS_LIGHT : i % 2 == 0 ? AppRepo.LIGHT : AppRepo.DARK);
            host.wireApp(button, favorites.get(i));
            dock.addView(button, new LinearLayout.LayoutParams(icon + 2 * pad, icon));
        }
    }

    // ---- Tarjetas y widgets ----

    private CardFrame newFrame(Logic.Card card) {
        CardFrame frame = new CardFrame(activity, card.type, this);
        View content;
        if (card.widgetId() >= 0) {
            content = widgetView(card.widgetId());
        } else if (Logic.isPhoto(card.type)) {
            content = photoView(card.type);
        } else if (Logic.isApp(card.type)) {
            content = tiles.create(true);
        } else if (Logic.isSpace(card.type)) {
            content = new View(activity);
        } else {
            content = new CardView(activity, card.type, art, feed.data, this);
            content.setContentDescription(describe(card.type));
        }
        frame.addView(content, new FrameLayout.LayoutParams(MATCH, MATCH));
        frame.setEditing(selected != null);
        return frame;
    }

    /** Las apps sueltas se rellenan cuando la lista de instaladas está lista. */
    private void bindApps() {
        if (!repo.loaded) return;
        for (Map.Entry<String, CardFrame> entry : frames.entrySet()) {
            if (!Logic.isApp(entry.getKey())) continue;
            View cell = entry.getValue().getChildAt(0);
            final AppItem app = repo.find(entry.getKey().substring(4));
            cell.setVisibility(app == null ? View.INVISIBLE : View.VISIBLE);
            if (app == null) continue;
            tiles.bind(cell, app);
            cell.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { host.launchApp(app, v); }
            });
        }
    }

    // ---- Fotos ----

    private View photoView(final String key) {
        final FrameLayout box = new FrameLayout(activity);
        box.setContentDescription(activity.getString(R.string.photo));
        Photos.load(activity.getApplicationContext(), key, new Photos.Callback() {
            @Override public void onPhoto(Bitmap bitmap, boolean cutout) { showPhoto(box, key, bitmap, cutout); }
        });
        return box;
    }

    private void showPhoto(FrameLayout box, final String key, Bitmap bitmap, boolean cutout) {
        box.removeAllViews();
        if (bitmap == null) {
            TextView empty = placeholder(R.string.photo_pick);
            empty.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { pickPhoto(key); }
            });
            box.addView(empty, new FrameLayout.LayoutParams(MATCH, MATCH));
            return;
        }
        ImageView image = new ImageView(activity);
        image.setImageBitmap(bitmap);
        image.setScaleType(cutout ? ImageView.ScaleType.FIT_CENTER : ImageView.ScaleType.CENTER_CROP);
        if (!cutout) {
            image.setOutlineProvider(new ViewOutlineProvider() {
                @Override public void getOutline(View view, Outline outline) {
                    outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), dp(glass ? 26 : 20));
                }
            });
            image.setClipToOutline(true);
        }
        if (glass && config.bool("photo_tint")) {
            ColorMatrix matrix = new ColorMatrix();
            matrix.setSaturation(0.45f);
            image.setColorFilter(new ColorMatrixColorFilter(matrix));
            image.setImageAlpha(215);
        }
        box.addView(image, new FrameLayout.LayoutParams(MATCH, MATCH));
    }

    private void pickPhoto(String key) {
        config.setRaw("pending_photo", key);
        try {
            activity.startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT)
                    .addCategory(Intent.CATEGORY_OPENABLE).setType("image/*"), PHOTO);
        } catch (RuntimeException e) {
            toast(R.string.not_available);
        }
    }

    private void onPhotoPicked(Uri uri) {
        final String key = config.raw("pending_photo");
        config.setRaw("pending_photo", "");
        if (key.isEmpty() || uri == null) return;
        Photos.save(activity.getApplicationContext(), uri, key, new Photos.Callback() {
            @Override public void onPhoto(Bitmap bitmap, boolean cutout) {
                CardFrame frame = frames.get(key);
                if (bitmap == null) toast(R.string.photo_failed);
                else if (frame != null) showPhoto((FrameLayout) frame.getChildAt(0), key, bitmap, cutout);
            }
        });
    }

    private TextView placeholder(int message) {
        TextView view = new TextView(activity);
        view.setText(message);
        view.setTextColor(glass ? palette.muted : 0xFFA3A7AB);
        view.setGravity(Gravity.CENTER);
        view.setPadding(dp(16), dp(16), dp(16), dp(16));
        view.setBackground(shape(glass ? palette.dark ? 0x26DCE8F5 : 0x73FFFFFF : palette.card, glass ? 26 : 20));
        return view;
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
        return placeholder(R.string.widget_missing);
    }

    private void save() {
        config.set(cardsKey, Logic.formatCards(cards));
        host.configSaved();
        layoutPages();
        if (started) feed.start(this, cards, glass);
    }

    /** Añade al final de la página que se está viendo. */
    private void addCard(Logic.Card card) {
        cards.add(Logic.endOfPage(cards, page), card);
        save();
        bindApps();
        select(card.type);
        reveal();
    }

    /** Lleva a la vista la tarjeta elegida, aunque haya cambiado de página. */
    private void reveal() {
        final CardFrame frame = selected == null ? null : frames.get(selected);
        if (frame == null) return;
        int at = boards.indexOf(frame.getParent());
        if (at < 0) return;
        if (at != page) showPage(at, true);
        final ScrollView scroll = scrolls.get(at);
        scroll.post(new Runnable() {
            @Override public void run() {
                boolean above = frame.getTop() < scroll.getScrollY();
                boolean below = frame.getBottom() > scroll.getScrollY() + scroll.getHeight();
                if (above || below) scroll.smoothScrollTo(0, Math.max(0, frame.getTop() - dp(24)));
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
        for (CardFrame frame : frames.values()) {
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
        changePhoto.setVisibility(Logic.isPhoto(key) ? View.VISIBLE : View.GONE);
    }

    void stopEditing() {
        if (selected == null) return;
        selected = null;
        for (CardFrame frame : frames.values()) {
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
        tool(row, "−", R.string.shorter, new Runnable() { @Override public void run() { resize(-1); } });
        tool(row, "+", R.string.taller, new Runnable() { @Override public void run() { resize(1); } });
        tool(row, "↔", R.string.wider, new Runnable() { @Override public void run() { widen(); } });
        changePhoto = tool(row, null, R.string.photo_change, new Runnable() { @Override public void run() { pickPhoto(selected); } });
        tool(row, null, R.string.remove, new Runnable() { @Override public void run() { removeSelected(); } });
        tool(row, null, R.string.done, new Runnable() { @Override public void run() { stopEditing(); } });
        HorizontalScrollView holder = new HorizontalScrollView(activity);
        holder.setHorizontalScrollBarEnabled(false);
        holder.addView(row);
        return holder;
    }

    private View tool(LinearLayout row, String symbol, int label, Runnable run) {
        TextView button = (TextView) pill(label, run);
        if (symbol != null) button.setText(symbol);
        button.setContentDescription(activity.getString(label));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(WRAP, dp(48));
        params.setMargins(dp(4), 0, dp(4), 0);
        row.addView(button, params);
        return button;
    }

    private void move(int step) {
        Logic.Card card = card(selected);
        int from = cards.indexOf(card), to = from + step;
        if (card == null || to < 0 || to >= cards.size()) return;
        Collections.swap(cards, from, to);
        save();
        reveal();
    }

    private void resize(int delta) {
        Logic.Card card = card(selected);
        if (card == null) return;
        int height = glass ? (Logic.rows(card.height) + delta) * Logic.ROW : card.height + 20 * delta;
        card.height = Math.max(glass ? Logic.ROW : Logic.MIN_CARD, Math.min(Logic.MAX_CARD, height));
        save();
    }

    private void widen() {
        Logic.Card card = card(selected);
        if (card == null) return;
        card.span = card.span >= Math.min(columns, 6) ? 1 : card.span + 1;
        save();
    }

    private void removeSelected() {
        Logic.Card card = card(selected);
        if (card == null) return;
        stopEditing();
        cards.remove(card);
        if (card.widgetId() >= 0) widgetHost.deleteAppWidgetId(card.widgetId());
        if (Logic.isPhoto(card.type)) Photos.delete(activity, card.type);
        save();
    }

    // ---- Menús ----

    private AlertDialog.Builder dialog(int title) {
        return new AlertDialog.Builder(activity, palette.dialogTheme).setTitle(title);
    }

    private void backgroundMenu() {
        final List<Integer> items = new ArrayList<>();
        Collections.addAll(items, R.string.add_card, R.string.add_widget, R.string.add_app, R.string.add_photo);
        if (glass) items.add(R.string.add_space);
        items.add(R.string.add_page);
        if (boards.size() > 1) items.add(R.string.remove_page);
        items.add(R.string.edit_cards);
        items.add(R.string.settings);
        String[] names = new String[items.size()];
        for (int i = 0; i < names.length; i++) names[i] = activity.getString(items.get(i));
        new AlertDialog.Builder(activity, palette.dialogTheme).setItems(names, new DialogInterface.OnClickListener() {
            @Override public void onClick(DialogInterface d, int which) { onBackgroundMenu(items.get(which)); }
        }).show();
    }

    private void onBackgroundMenu(int item) {
        if (item == R.string.add_card) {
            pickCard();
        } else if (item == R.string.add_widget) {
            pickWidget();
        } else if (item == R.string.add_app) {
            pickApps();
        } else if (item == R.string.add_photo) {
            String key = Logic.freeKey(cards, "photo#");
            Photos.delete(activity, key);
            addCard(new Logic.Card(key, glass ? 2 : 1, 240));
            stopEditing();
            pickPhoto(key);
        } else if (item == R.string.add_space) {
            addCard(new Logic.Card(Logic.freeKey(cards, "space#"), 1, Logic.ROW));
        } else if (item == R.string.add_page) {
            cards.add(Logic.endOfPage(cards, page), new Logic.Card(Logic.freeKey(cards, "page#"), 1, Logic.ROW));
            page++;
            save();
        } else if (item == R.string.remove_page) {
            // Se quita la separación: las tarjetas pasan a la página vecina, no se pierden.
            cards.remove(Logic.endOfPage(cards, Math.max(0, page - 1)));
            page = Math.max(0, page - 1);
            save();
        } else if (item == R.string.edit_cards) {
            List<Logic.Card> shown = Logic.pages(cards).get(page);
            if (!shown.isEmpty()) select(shown.get(0).type);
        } else {
            host.openSettings();
        }
    }

    private void pickApps() {
        final List<AppItem> free = new ArrayList<>();
        for (AppItem app : repo.apps) if (card("app@" + app.key) == null) free.add(app);
        String[] names = new String[free.size()];
        for (int i = 0; i < names.length; i++) names[i] = free.get(i).name;
        final List<AppItem> chosen = new ArrayList<>();
        dialog(R.string.add_app).setMultiChoiceItems(names, null, new DialogInterface.OnMultiChoiceClickListener() {
            @Override public void onClick(DialogInterface d, int which, boolean on) {
                if (on) chosen.add(free.get(which));
                else chosen.remove(free.get(which));
            }
        }).setNegativeButton(R.string.cancel, null).setPositiveButton(R.string.done, new DialogInterface.OnClickListener() {
            @Override public void onClick(DialogInterface d, int which) {
                for (AppItem app : chosen)
                    cards.add(Logic.endOfPage(cards, page), new Logic.Card("app@" + app.key, 1, Logic.ROW));
                save();
                bindApps();
            }
        }).show();
    }

    private void pickCard() {
        final List<String> free = new ArrayList<>();
        for (String type : glass ? GLASS_TYPES : TYPES) if (card(type) == null) free.add(type);
        if (free.isEmpty()) {
            toast(R.string.all_cards_used);
            return;
        }
        String[] names = new String[free.size()];
        for (int i = 0; i < names.length; i++) names[i] = activity.getString(titleOf(free.get(i)));
        dialog(R.string.add_card).setItems(names, new DialogInterface.OnClickListener() {
            @Override public void onClick(DialogInterface d, int which) {
                String type = free.get(which);
                boolean low = type.equals("time") || type.equals("battery") || type.equals("music") || type.equals("storage");
                addCard(new Logic.Card(type, glass ? 2 : 1, glass ? low ? 120 : 240 : CardArt.height(type)));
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
        float wDp = info.minWidth / density, hDp = info.minHeight / density;
        int span, height;
        if (glass) {
            float cell = config.num("glass_cell") + 16;
            span = Math.max(1, Math.round((wDp + 16) / cell));
            height = Math.max(1, Math.round((hDp + 16) / cell)) * Logic.ROW;
        } else {
            float columnDp = (pager.getWidth() / density - 16 * (columns - 1)) / columns;
            span = columnDp < 40 || wDp <= columnDp + 24 ? 1 : 2;
            height = columnDp < 40 ? 160 : Math.round(Math.max(90, hDp) * CardArt.WIDTH / columnDp);
        }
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

    void onResult(int request, boolean ok, Intent data) {
        if (request == PHOTO) {
            onPhotoPicked(ok && data != null ? data.getData() : null);
            return;
        }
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
            case "calendar":
                open(Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_CALENDAR));
                break;
            case "clock":
            case "time":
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
