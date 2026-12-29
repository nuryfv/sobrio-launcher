package app.sobrio.launcher;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Reglas sin dependencias de Android, para poder probarlas en cualquier JVM. */
final class Logic {
    private Logic() {}

    /** Un ajuste: valor por defecto y valores válidos. */
    static final class Spec {
        final Object def;
        final int min, max;
        final String[] options;

        Spec(Object def, int min, int max, String[] options) {
            this.def = def;
            this.min = min;
            this.max = max;
            this.options = options;
        }
    }

    static final Map<String, Spec> SPECS = new LinkedHashMap<>();

    private static void bool(String key, boolean def) { SPECS.put(key, new Spec(def, 0, 0, null)); }
    private static void num(String key, int def, int min, int max) { SPECS.put(key, new Spec(def, min, max, null)); }
    private static void choice(String key, String... options) { SPECS.put(key, new Spec(options[0], 0, 0, options)); }
    private static void text(String key) { text(key, ""); }
    private static void text(String key, String def) { SPECS.put(key, new Spec(def, 0, 0, null)); }

    static {
        // La primera opción de cada "choice" es el valor por defecto.
        choice("home_style", "classic", "dots", "glass");
        choice("layout", "split", "centered");
        choice("align", "center", "left");
        bool("show_clock", true);
        num("clock_size", 88, 40, 160);
        bool("show_date", true);
        bool("show_battery", false);
        bool("apps_button", true);
        choice("style", "icons_text", "icons", "text");
        bool("grayscale", false);
        num("icon_size", 56, 36, 96);
        num("text_size", 14, 11, 30);
        num("cols_home", 0, 0, 10);
        num("cols_drawer", 0, 0, 10);
        bool("auto_keyboard", false);
        choice("theme", "system", "light", "dark", "black");
        choice("background", "solid", "wallpaper");
        num("dim", 40, 0, 90);
        choice("orientation", "auto", "landscape", "portrait");
        bool("fullscreen", false);
        // Estilo de puntos. Cada línea de "cards" es tipo:ancho en columnas:alto.
        text("cards", "weather:1:210\nclock:1:150\nbattery:1:120\nmessage:1:190\nagenda:1:140\n"
                + "toggles:1:170\nmusic:1:110\nusage:1:140\nstorage:1:110");
        num("card_cols", 0, 0, 6);
        // Estilo de cristal: cada fila de la cuadrícula son 120 de alto; "page#n" empieza otra página.
        text("glass_cards", "clock:2:240\nweather:2:240\ncalendar:2:240\nphoto#1:2:240\ntoggles:2:240\nagenda:2:240\n"
                + "message:2:240\nmusic:2:120\nbattery:2:120\npage#1:1:120\ntime:2:120\nusage:2:240\nphoto#2:2:240\nstorage:2:120");
        num("glass_cell", 118, 80, 160);
        choice("glass_tint", "navy", "graphite", "forest", "plum");
        bool("glass_grid", true);
        bool("photo_tint", true);
        bool("show_dock", true);
        text("user_name");
        text("phrase");
        text("city");
        bool("mono_icons", true);
        text("favorites");
        text("hidden");
        text("renames");
    }

    /** Valida un valor externo; devuelve null si no sirve para esa clave. */
    static Object coerce(String key, Object value) {
        Spec spec = SPECS.get(key);
        if (spec == null || value == null) return null;
        if (spec.def instanceof Boolean) return value instanceof Boolean ? value : null;
        if (spec.def instanceof Integer) {
            if (!(value instanceof Number)) return null;
            double n = ((Number) value).doubleValue();
            return (int) Math.max(spec.min, Math.min(spec.max, n));
        }
        if (!(value instanceof String)) return null;
        if (spec.options == null) return value;
        for (String option : spec.options) if (option.equals(value)) return value;
        return null;
    }

    static String normalize(String s) {
        return Normalizer.normalize(s, Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "").toLowerCase(Locale.ROOT).trim();
    }

    /** 0 = empieza por la búsqueda, 1 = empieza una palabra, 2 = la contiene, -1 = no coincide. */
    static int rank(String normalizedName, String normalizedQuery) {
        if (normalizedQuery.isEmpty() || normalizedName.startsWith(normalizedQuery)) return 0;
        int at = normalizedName.indexOf(normalizedQuery);
        if (at < 0) return -1;
        while (at >= 0) {
            if (!Character.isLetterOrDigit(normalizedName.charAt(at - 1))) return 1;
            at = normalizedName.indexOf(normalizedQuery, at + 1);
        }
        return 2;
    }

    /** Columnas pedidas, o las que quepan si es automático (0). */
    static int columns(int requested, int availableDp, int cellDp, int maxAuto) {
        if (requested > 0) return requested;
        return Math.max(1, Math.min(maxAuto, availableDp / Math.max(1, cellDp)));
    }

    static List<String> lines(String s) {
        List<String> out = new ArrayList<>();
        for (String line : s.split("\n")) if (!line.isEmpty() && !out.contains(line)) out.add(line);
        return out;
    }

    static String join(Collection<String> items) {
        StringBuilder sb = new StringBuilder();
        for (String item : items) {
            if (sb.length() > 0) sb.append('\n');
            sb.append(item);
        }
        return sb.toString();
    }

    static Map<String, String> parseRenames(String s) {
        Map<String, String> out = new LinkedHashMap<>();
        for (String line : s.split("\n")) {
            int tab = line.indexOf('\t');
            if (tab > 0 && tab < line.length() - 1) out.put(line.substring(0, tab), line.substring(tab + 1));
        }
        return out;
    }

    static String formatRenames(Map<String, String> renames) {
        List<String> out = new ArrayList<>();
        for (Map.Entry<String, String> e : renames.entrySet()) {
            String name = e.getValue().replaceAll("\\s+", " ").trim();
            if (!name.isEmpty()) out.add(e.getKey() + "\t" + name);
        }
        return join(out);
    }

    /**
     * Mueve una app un puesto entre las que están instaladas. Las que faltan en esta tablet
     * conservan su sitio, para que una configuración importada no pierda nada.
     */
    static List<String> move(List<String> all, Collection<String> installed, String key, int step) {
        List<String> out = new ArrayList<>(all);
        int from = out.indexOf(key);
        if (from < 0) return out;
        int to = from + step;
        while (to >= 0 && to < out.size() && !installed.contains(out.get(to))) to += step;
        if (to < 0 || to >= out.size()) return out;
        out.set(from, out.get(to));
        out.set(to, key);
        return out;
    }

    // ---- Tarjetas del estilo de puntos ----

    static final int MIN_CARD = 80, MAX_CARD = 720;

    /** Una tarjeta propia ("clock") o un widget de Android ("widget#12"). */
    static final class Card {
        final String type;
        int span, height;

        Card(String type, int span, int height) {
            this.type = type;
            this.span = Math.max(1, Math.min(6, span));
            this.height = Math.max(MIN_CARD, Math.min(MAX_CARD, height));
        }

        int widgetId() { return isWidget(type) ? parse(type.substring(7), -1) : -1; }
    }

    static boolean isPage(String type) { return type.startsWith("page#"); }
    static boolean isPhoto(String type) { return type.startsWith("photo#"); }
    static boolean isSpace(String type) { return type.startsWith("space#"); }
    static boolean isApp(String type) { return type.startsWith("app@"); }

    /** Reparte la lista en páginas; siempre hay al menos una. */
    static List<List<Card>> pages(List<Card> cards) {
        List<List<Card>> out = new ArrayList<>();
        out.add(new ArrayList<Card>());
        for (Card card : cards) {
            if (isPage(card.type)) out.add(new ArrayList<Card>());
            else out.get(out.size() - 1).add(card);
        }
        return out;
    }

    /** Posición de la lista donde termina una página. */
    static int endOfPage(List<Card> cards, int page) {
        for (int i = 0; i < cards.size(); i++) if (isPage(cards.get(i).type) && page-- == 0) return i;
        return cards.size();
    }

    /** Primer nombre libre: photo#1, photo#2... */
    static String freeKey(List<Card> cards, String prefix) {
        for (int n = 1; ; n++) {
            boolean used = false;
            for (Card card : cards) used |= card.type.equals(prefix + n);
            if (!used) return prefix + n;
        }
    }

    static final int ROW = 120;

    static int rows(int height) { return Math.max(1, Math.round(height / (float) ROW)); }

    /** Columnas pares de la cuadrícula de cristal, según el tamaño de casilla pedido. */
    static int glassColumns(int availableDp, int cellDp, int gapDp) {
        int fit = 2 * Math.round((availableDp + gapDp) / (2f * (cellDp + gapDp)));
        return Math.max(4, Math.min(cellDp >= 100 ? 8 : 12, fit));
    }

    static boolean isWidget(String type) { return type.startsWith("widget#"); }

    private static int parse(String s, int fallback) {
        try {
            return Integer.parseInt(s.trim());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    static List<Card> parseCards(String s) {
        List<Card> out = new ArrayList<>();
        List<String> seen = new ArrayList<>();
        for (String line : lines(s)) {
            String[] part = line.split(":");
            if (part.length != 3 || part[0].isEmpty() || seen.contains(part[0])) continue;
            seen.add(part[0]);
            out.add(new Card(part[0], parse(part[1], 1), parse(part[2], 160)));
        }
        return out;
    }

    static String formatCards(List<Card> cards) {
        List<String> out = new ArrayList<>();
        for (Card c : cards) out.add(c.type + ":" + c.span + ":" + c.height);
        return join(out);
    }

    /** Los números de widget solo valen en la tablet que los creó, así que no se exportan. */
    static String withoutWidgets(String s) {
        List<Card> cards = parseCards(s);
        for (int i = cards.size() - 1; i >= 0; i--) if (isWidget(cards.get(i).type)) cards.remove(i);
        return formatCards(cards);
    }

    /** Tarjetas importadas más los widgets que ya había en esta tablet. */
    static String importCards(String imported, String current) {
        List<Card> cards = parseCards(withoutWidgets(imported));
        for (Card card : parseCards(current)) if (isWidget(card.type)) cards.add(card);
        return formatCards(cards);
    }

    static int cardColumns(int requested, int availableDp) {
        if (requested > 0) return requested;
        return availableDp >= 1000 ? 4 : availableDp >= 840 ? 3 : 2;
    }

    /**
     * Coloca cada tarjeta en el hueco más alto disponible, en orden.
     * Devuelve {columna, y, columnas que ocupa} por tarjeta y, al final, {0, alto total, 0}.
     */
    static int[][] pack(int[] spans, int[] heights, int columns, int gap) {
        int[] bottom = new int[columns];
        int[][] out = new int[spans.length + 1][];
        int total = 0;
        for (int i = 0; i < spans.length; i++) {
            int span = Math.max(1, Math.min(columns, spans[i])), best = 0, bestY = Integer.MAX_VALUE;
            for (int c = 0; c + span <= columns; c++) {
                int y = 0;
                for (int k = c; k < c + span; k++) y = Math.max(y, bottom[k]);
                if (y < bestY) {
                    bestY = y;
                    best = c;
                }
            }
            for (int k = best; k < best + span; k++) bottom[k] = bestY + heights[i] + gap;
            total = Math.max(total, bestY + heights[i]);
            out[i] = new int[]{best, bestY, span};
        }
        out[spans.length] = new int[]{0, total, 0};
        return out;
    }

    // ---- Tiempo de pantalla ----

    /** Suma el tramo [from, to) en los días que toca; dayStarts tiene un límite más que bins. */
    static void addUsage(long[] bins, long[] dayStarts, long from, long to) {
        for (int i = 0; i < bins.length; i++) {
            long part = Math.min(to, dayStarts[i + 1]) - Math.max(from, dayStarts[i]);
            if (part > 0) bins[i] += part;
        }
    }

    /** Código WMO del pronóstico al dibujo de CardArt. */
    static int skyKind(int code, boolean day) {
        if (code <= 1) return day ? 0 : 1;
        if (code == 2) return day ? 2 : 3;
        if (code == 3) return 3;
        if (code <= 48) return 4;
        if (code <= 67 || (code >= 80 && code <= 82)) return 5;
        if (code <= 77 || code == 85 || code == 86) return 6;
        return 7;
    }
}
