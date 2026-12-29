package app.sobrio.launcher;
import android.graphics.Canvas; import java.awt.*; import java.awt.geom.*; import java.awt.image.BufferedImage; import java.util.*;
/** Dibuja las tarjetas con el código real de la app y datos de ejemplo. */
public final class Preview {
    static CardData sample() {
        CardData d = new CardData();
        d.weekday = "LUNES"; d.day = "28 DICIEMBRE 2026"; d.time = "09:35"; d.greeting = "BUENOS DÍAS";
        d.hello = "Hola, Nury"; d.phrase = "Pequeños pasos cada día llevan a grandes cambios.";
        d.batteryTitle = "BATERÍA"; d.battery = 41; d.batteryState = "EN USO";
        d.weatherReady = true; d.temperature = "24°"; d.sky = "PARC. NUBLADO"; d.city = "FLORIDABLANCA"; d.skyKind = 2;
        d.hourly = new double[]{23, 24, 26, 27, 28, 27, 26, 24, 23, 22, 21, 21, 20}; d.hourLabels = new String[]{"9", "12", "15", "18", "21"};
        d.agendaTitle = "AGENDA DE HOY"; d.events.add(new CardData.Event("10:00", "Reunión", 1, 0, 0));
        d.events.add(new CardData.Event("14:30", "Revisión de proyecto", 2, 0, 0)); d.events.add(new CardData.Event("19:00", "Gimnasio", 3, 0, 0));
        d.usageTitle = "TIEMPO DE PANTALLA"; d.usageToday = "2H 45M"; d.usageDays = new long[]{120, 95, 130, 70, 125, 90, 165}; d.dayLetters = "M,X,J,V,S,D,L".split(",");
        d.storageTitle = "ALMACENAMIENTO"; d.storageUsed = 64; d.storageDetail = "46 GB LIBRES DE 128 GB";
        d.musicTitle = "MÚSICA"; d.playing = true; d.wifi = true; d.location = true;
        d.hour = 9; d.minute = 35; d.shortDate = "Lun 28 dic"; d.range = "Máx 28°  Mín 19°"; d.monthTitle = "Diciembre 2026"; d.weekLetters = "L,M,X,J,V,S,D".split(","); d.monthOffset = 1; d.monthDays = 31; d.monthToday = 28;
        if (EN) english(d);
        return d;
    }
    static final boolean EN = "en".equals(System.getProperty("lang"));
    static void english(CardData d) {
        d.weekday = "MONDAY"; d.day = "28 DECEMBER 2026"; d.greeting = "GOOD MORNING"; d.hello = "Hi, Alex"; d.phrase = "Small steps every day lead to big changes.";
        d.batteryTitle = "BATTERY"; d.batteryState = "IN USE"; d.sky = "PARTLY CLOUDY"; d.city = "BUCARAMANGA"; d.agendaTitle = "TODAY’S SCHEDULE"; d.events.clear();
        String[][] e = {{"10:00", "Meeting"}, {"14:30", "Project review"}, {"19:00", "Gym"}}; for (String[] x : e) d.events.add(new CardData.Event(x[0], x[1], 1, 0, 0));
        d.usageTitle = "SCREEN TIME"; d.dayLetters = "T,W,T,F,S,S,M".split(","); d.storageTitle = "STORAGE"; d.storageDetail = "46 GB FREE OF 128 GB"; d.musicTitle = "MUSIC";
        d.shortDate = "Mon 28 Dec"; d.range = "High 28°  Low 19°"; d.monthTitle = "December 2026"; d.weekLetters = "S,M,T,W,T,F,S".split(","); d.monthOffset = 2;
    }
    /** Símbolos genéricos para el dock de muestra. */
    static void glyph(Graphics2D g, int i, double cx, double cy, Color c) {
        g = (Graphics2D) g.create(); g.translate(cx, cy); g.setColor(c); g.setStroke(new BasicStroke(2.4f, 1, 1));
        if (i == 0) { g.draw(new Ellipse2D.Double(-11, -11, 22, 22)); g.fill(new Polygon(new int[]{6, 2, -6, -2}, new int[]{-6, 2, 6, -2}, 4)); }
        else if (i == 1) { g.draw(new RoundRectangle2D.Double(-12, -9, 24, 18, 5, 5)); g.drawPolyline(new int[]{-11, 0, 11}, new int[]{-7, 2, -7}, 3); }
        else if (i == 2) { g.draw(new RoundRectangle2D.Double(-11, -10, 22, 21, 5, 5)); g.drawLine(-11, -4, 11, -4); g.fill(new Rectangle2D.Double(2, 2, 5, 5)); }
        else if (i == 3) { g.draw(new RoundRectangle2D.Double(-12, -8, 24, 17, 6, 6)); g.draw(new Ellipse2D.Double(-5, -4, 10, 10)); g.drawLine(-4, -11, 4, -11); }
        else if (i == 4) { g.fill(new Ellipse2D.Double(-9, 3, 8, 7)); g.fill(new Ellipse2D.Double(3, 1, 8, 7)); g.drawPolyline(new int[]{-2, -2, 10, 10}, new int[]{6, -9, -11, 4}, 4); }
        else for (int k = -1; k <= 1; k++) { g.drawLine(-11, k * 7, 11, k * 7); g.fill(new Ellipse2D.Double(k * 5 - 3, k * 7 - 3, 6, 6)); }
        g.dispose();
    }
    static void photo(Graphics2D g, int x, int y, int w, int h, int kind) {
        Shape old = g.getClip(); g.clip(new RoundRectangle2D.Float(x, y, w, h, 52, 52));
        g.setPaint(new GradientPaint(x, y, new Color(kind == 0 ? 0x8FA6B8 : 0x3F5870), x, y + h, new Color(kind == 0 ? 0xC9B9A8 : 0x9A8C93))); g.fillRect(x, y, w, h);
        g.setColor(new Color(0xE8DFD2)); g.fill(new Ellipse2D.Double(x + w * .62, y + h * .2, w * .17, w * .17));
        int[] tones = {0x6F8698, 0x4A6073, 0x2A3B4B};
        for (int k = 0; k < 3; k++) { GeneralPath m = new GeneralPath(); m.moveTo(x, y + h); for (int i = 0; i <= w; i += 2) m.lineTo(x + i, y + h * (.52 + k * .14) - Math.abs(Math.sin(i / (46.0 - 9 * k) + k * 1.7 + kind)) * h * .2); m.lineTo(x + w, y + h); m.closePath(); g.setColor(new Color(tones[k])); g.fill(m); }
        g.setClip(old);
    }
    public static void main(String[] a) throws Exception { shot(800, 1280, "portrait"); shot(1280, 800, "landscape"); skies(art(), "skies", 0x55585B); glass(1280, 800, 0, "glass-1"); glass(1280, 800, 1, "glass-2"); glass(800, 1280, 0, "glass-portrait"); skies(new GlassArt(true, 0xFFF0321E), "glass-skies", 0x12233A); }
    static Graphics2D g(BufferedImage im, float s) { Graphics2D g = im.createGraphics(); g.scale(s, s);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE); return g; }
    static CardArt art() { return new CardArt(0xFF101112, 0xFFF2F3F4, 0xFFA3A7AB, 0xFFE4E5E7, 0xFF17181A, 0xFFFFFFFF, 0xFFF0321E); }
    static void shot(int W, int H, String name) throws Exception {
        BufferedImage im = new BufferedImage(W, H, BufferedImage.TYPE_INT_RGB); Graphics2D g = g(im, 1);
        g.setColor(new Color(0x55585B)); g.fillRect(0, 0, W, H);
        java.util.List<Logic.Card> cards = Logic.parseCards((String) Logic.SPECS.get("cards").def);
        int room = W - 64, cols = Logic.cardColumns(0, room), gap = 16, colW = (room - gap * (cols - 1)) / cols;
        int n = cards.size(); int[] spans = new int[n], hs = new int[n];
        for (int i = 0; i < n; i++) { spans[i] = cards.get(i).span; hs[i] = Math.round(cards.get(i).height * colW / 240f); }
        int[][] at = Logic.pack(spans, hs, cols, gap); CardData d = sample(); CardArt art = art();
        for (int i = 0; i < n; i++) { Graphics2D sub = (Graphics2D) g.create(); sub.translate(32 + at[i][0] * (colW + gap), 40 + at[i][1]);
            art.draw(new Canvas(sub), cards.get(i).type, d, colW * at[i][2] + gap * (at[i][2] - 1), hs[i], CardArt.newHits()); }
        System.out.println(name + " cols=" + cols + " alto=" + at[n][1] + " de " + (H - 40 - 150));
        g.setColor(new Color(255, 255, 255, 38)); int dw = 5 * 88 + 24; g.fill(new RoundRectangle2D.Float((W - dw) / 2f, H - 92, dw, 76, 76, 76));
        for (int i = 0; i < 5; i++) { g.setColor(new Color(i % 2 == 0 ? 0xE4E5E7 : 0x101112)); g.fill(new Ellipse2D.Float((W - dw) / 2f + 12 + i * 88 + 16, H - 82, 56, 56)); glyph(g, i, (W - dw) / 2f + 56 + i * 88, H - 54, new Color(i % 2 == 0 ? 0x17181A : 0xF2F3F4)); }
        g.setColor(new Color(0x101112)); g.fill(new RoundRectangle2D.Float(W / 2f - 56, H - 134, 112, 34, 34, 34));
        Canvas c = new Canvas(g); android.graphics.Paint p = new android.graphics.Paint(1); p.setTypeface(android.graphics.Typeface.MONOSPACE); p.setColor(-1); p.setTextSize(13); c.drawText(EN ? "SEARCH" : "BUSCAR", W / 2f - 24, H - 112, p);
        javax.imageio.ImageIO.write(im, "png", new java.io.File("build/preview-" + name + ".png"));
    }
    static void skies(CardArt art, String name, int bg) throws Exception {
        BufferedImage im = new BufferedImage(1300, 480, BufferedImage.TYPE_INT_RGB); Graphics2D g = g(im, 1); g.setColor(new Color(bg)); g.fillRect(0, 0, 1300, 480);
        for (int i = 0; i < 8; i++) { CardData d = sample(); d.skyKind = i; Graphics2D s = (Graphics2D) g.create(); s.translate(5 + i % 5 * 258, 5 + i / 5 * 230); art.draw(new Canvas(s), "weather", d, 250, 220, CardArt.newHits()); }
        CardData e = new CardData(); e.agendaTitle = "AGENDA DE HOY"; e.agendaHint = "Toca para conectar tu calendario"; e.battery = 9; e.batteryTitle = "BATERÍA"; e.batteryState = "CARGANDO";
        int x = 779; for (String t : new String[]{"agenda", "battery"}) { Graphics2D s = (Graphics2D) g.create(); s.translate(x, 235); art.draw(new Canvas(s), t, e, 250, 200, CardArt.newHits()); x += 258; }
        javax.imageio.ImageIO.write(im, "png", new java.io.File("build/preview-" + name + ".png"));
    }
    static void glass(int W, int H, int page, String name) throws Exception {
        BufferedImage im = new BufferedImage(W, H, BufferedImage.TYPE_INT_RGB); Graphics2D g = g(im, 1);
        g.setPaint(new GradientPaint(0, 0, new Color(0x1B3145), W, H, new Color(0x081528))); g.fillRect(0, 0, W, H);
        g.setColor(new Color(255, 255, 255, 26)); for (int x = 40; x < W; x += 72) g.fillRect(x, 0, 1, H); for (int y = 20; y < H; y += 72) g.fillRect(0, y, W, 1);
        java.util.List<Logic.Card> cards = Logic.pages(Logic.parseCards((String) Logic.SPECS.get("glass_cards").def)).get(page);
        int room = W - 64, gap = 16, cols = Logic.glassColumns(room, 118, gap), cell = Math.min(118, (room - gap * (cols - 1)) / cols), left = (W - cols * cell - gap * (cols - 1)) / 2;
        int n = cards.size(); int[] spans = new int[n], hs = new int[n];
        for (int i = 0; i < n; i++) { int r = Logic.rows(cards.get(i).height); spans[i] = cards.get(i).span; hs[i] = r * cell + (r - 1) * gap; }
        int[][] at = Logic.pack(spans, hs, cols, gap); CardData d = sample(); d.sky = "Parcialmente nublado"; d.city = "Floridablanca"; d.batteryTitle = "Batería"; d.batteryState = "En uso"; d.agendaTitle = "Agenda de hoy"; d.usageTitle = "Tiempo de pantalla"; d.storageTitle = "Almacenamiento"; d.storageDetail = "183 GB libres de 245 GB"; d.usageToday = "2 h 45 min"; d.musicTitle = "Música";
        if (EN) { d.sky = "Partly cloudy"; d.city = "Bucaramanga"; d.batteryTitle = "Battery"; d.batteryState = "In use"; d.agendaTitle = "Today’s schedule"; d.usageTitle = "Screen time"; d.storageTitle = "Storage"; d.storageDetail = "46 GB free of 128 GB"; d.musicTitle = "Music"; }
        CardArt art = new GlassArt(true, 0xFFF0321E);
        for (int i = 0; i < n; i++) { Graphics2D sub = (Graphics2D) g.create(); sub.translate(left + at[i][0] * (cell + gap), 40 + at[i][1]);
            art.draw(new Canvas(sub), cards.get(i).type, d, cell * at[i][2] + gap * (at[i][2] - 1), hs[i], CardArt.newHits()); }
        Canvas c = new Canvas(g); android.graphics.Paint p = new android.graphics.Paint(1); p.setTypeface(android.graphics.Typeface.SANS_SERIF); p.setTextSize(14); p.setColor(0xFFAEBBC8);
        for (int i = 0; i < n; i++) if (Logic.isPhoto(cards.get(i).type)) photo(g, left + at[i][0] * (cell + gap), 40 + at[i][1], cell * 2 + gap, hs[i], page);
        int dw = 6 * 72 + 28, dx = (W - dw) / 2, dy = H - 92; g.setColor(new Color(0x4DDCE8F5, true)); g.fill(new RoundRectangle2D.Float(dx, dy, dw, 76, 52, 52));
        for (int i = 0; i < 6; i++) { RoundRectangle2D.Float t = new RoundRectangle2D.Float(dx + 22 + i * 72, dy + 10, 56, 56, 30, 30); g.setColor(new Color(0x38DCE8F5, true)); g.fill(t); g.setColor(new Color(0x52E8F1FA, true)); g.draw(t); glyph(g, i, dx + 50 + i * 72, dy + 38, new Color(0xF2F5F8)); }
        g.setColor(new Color(0xF1F5F9)); g.setStroke(new BasicStroke(2.2f, 1, 1)); g.drawPolyline(new int[]{W / 2 - 6, W / 2, W / 2 + 6}, new int[]{dy - 18, dy - 24, dy - 18}, 3);
        g.fill(new RoundRectangle2D.Float(W / 2f - 13, dy - 48, 16, 7, 7, 7)); g.setColor(new Color(0x40FFFFFF, true)); g.fill(new RoundRectangle2D.Float(W / 2f + 9, dy - 48, 7, 7, 7, 7));
        System.out.println(name + " cols=" + cols + " casilla=" + cell + " alto=" + at[n][1]);
        javax.imageio.ImageIO.write(im, "png", new java.io.File("build/preview-" + name + ".png"));
    }
}
