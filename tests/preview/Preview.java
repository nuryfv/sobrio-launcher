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
        return d;
    }
    public static void main(String[] a) throws Exception { shot(800, 1280, "portrait"); shot(1280, 800, "landscape"); skies(); }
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
        for (int i = 0; i < 5; i++) { g.setColor(new Color(i % 2 == 0 ? 0xE4E5E7 : 0x101112)); g.fill(new Ellipse2D.Float((W - dw) / 2f + 12 + i * 88 + 16, H - 82, 56, 56)); }
        g.setColor(new Color(0x101112)); g.fill(new RoundRectangle2D.Float(W / 2f - 56, H - 134, 112, 34, 34, 34));
        Canvas c = new Canvas(g); android.graphics.Paint p = new android.graphics.Paint(1); p.setTypeface(android.graphics.Typeface.MONOSPACE); p.setColor(-1); p.setTextSize(13); c.drawText("BUSCAR", W / 2f - 22, H - 112, p);
        javax.imageio.ImageIO.write(im, "png", new java.io.File("build/preview-" + name + ".png"));
    }
    static void skies() throws Exception {
        BufferedImage im = new BufferedImage(1300, 480, BufferedImage.TYPE_INT_RGB); Graphics2D g = g(im, 1); g.setColor(new Color(0x55585B)); g.fillRect(0, 0, 1300, 480);
        for (int i = 0; i < 8; i++) { CardData d = sample(); d.skyKind = i; Graphics2D s = (Graphics2D) g.create(); s.translate(5 + i % 5 * 258, 5 + i / 5 * 230); art().draw(new Canvas(s), "weather", d, 250, 220, CardArt.newHits()); }
        CardData e = new CardData(); e.agendaTitle = "AGENDA DE HOY"; e.agendaHint = "Toca para conectar tu calendario"; e.battery = 9; e.batteryTitle = "BATERÍA"; e.batteryState = "CARGANDO";
        int x = 779; for (String t : new String[]{"agenda", "battery"}) { Graphics2D s = (Graphics2D) g.create(); s.translate(x, 235); art().draw(new Canvas(s), t, e, 250, 200, CardArt.newHits()); x += 258; }
        javax.imageio.ImageIO.write(im, "png", new java.io.File("build/preview-skies.png"));
    }
}
