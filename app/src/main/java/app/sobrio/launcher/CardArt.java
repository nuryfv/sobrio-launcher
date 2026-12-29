package app.sobrio.launcher;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Dibuja las tarjetas propias. Todo se expresa sobre un ancho de referencia de 240 unidades y se
 * escala al tamaño real. Solo se redibuja cuando cambia un dato.
 */
class CardArt {
    static final float WIDTH = 240;

    static final int SUN = 0, MOON = 1, PARTLY = 2, CLOUD = 3, FOG = 4, RAIN = 5, SNOW = 6, STORM = 7;

    private static final String[] CLOUD_DOTS = {
            "....####.....", "...#....##...", "..#.......#..", ".##........#.", "#...........#", "#...........#", ".###########."};

    /** Alto de referencia de cada tarjeta, para un ancho de 240. */
    static int height(String type) {
        switch (type) {
            case "clock": return 150;
            case "weather": return 210;
            case "message": return 190;
            case "battery": return 120;
            case "toggles": return 170;
            case "agenda": return 140;
            case "usage": return 140;
            case "music": return 110;
            case "storage": return 110;
            default: return 160;
        }
    }

    protected final int cardColor, onCard, mutedOnCard, lightCard, onLight, onBackground, accent;
    /** Botones y barras destacadas, su contenido, y las barras apagadas. */
    protected int strong = 0xFFFFFFFF, onStrong = 0xFF101011, faint = 0xFF4A4C4F;
    protected final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    protected final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    protected final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    protected final RectF rect = new RectF();
    protected final Path path = new Path();

    CardArt(int cardColor, int onCard, int mutedOnCard, int lightCard, int onLight, int onBackground, int accent) {
        this.cardColor = cardColor;
        this.onCard = onCard;
        this.mutedOnCard = mutedOnCard;
        this.lightCard = lightCard;
        this.onLight = onLight;
        this.onBackground = onBackground;
        this.accent = accent;
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeCap(Paint.Cap.ROUND);
        stroke.setStrokeJoin(Paint.Join.ROUND);
    }

    /** Dibuja la tarjeta y deja en hits las zonas que responden al toque. */
    void draw(Canvas canvas, String type, CardData d, float width, float height, Map<String, RectF> hits) {
        hits.clear();
        float s = Math.min(width / WIDTH, height / referenceHeight(type));
        float w = width / s, h = height / s;
        canvas.save();
        canvas.scale(s, s);
        switch (type) {
            case "clock": clock(canvas, d, w, h); break;
            case "weather": weather(canvas, d, w, h); break;
            case "message": message(canvas, d, w, h); break;
            case "battery": battery(canvas, d, w, h); break;
            case "toggles": toggles(canvas, d, w, h, hits); break;
            case "agenda": agenda(canvas, d, w, h, hits); break;
            case "usage": usage(canvas, d, w, h); break;
            case "music": music(canvas, d, w, h, hits); break;
            case "storage": storage(canvas, d, w, h); break;
            default: extra(canvas, type, d, w, h);
        }
        canvas.restore();
        for (RectF hit : hits.values()) hit.set(hit.left * s, hit.top * s, hit.right * s, hit.bottom * s);
    }

    /** Alto para el que está pensado el dibujo; otros estilos pueden cambiarlo. */
    protected int referenceHeight(String type) { return height(type); }

    /** Tarjetas que solo tienen otros estilos. */
    protected void extra(Canvas c, String type, CardData d, float w, float h) { card(c, w, h, cardColor); }

    static Map<String, RectF> newHits() { return new LinkedHashMap<>(); }

    // ---- Piezas ----

    protected void card(Canvas c, float w, float h, int color) {
        fill.setColor(color);
        rect.set(0, 0, w, h);
        c.drawRoundRect(rect, 20, 20, fill);
    }

    protected void mono(Canvas c, String s, float x, float baseline, float size, int color, float maxWidth) {
        type(c, s, x, baseline, size, color, maxWidth, Typeface.MONOSPACE, 0.04f);
    }

    protected void sans(Canvas c, String s, float x, float baseline, float size, int color, float maxWidth) {
        type(c, s, x, baseline, size, color, maxWidth, Typeface.SANS_SERIF, 0);
    }

    protected void type(Canvas c, String s, float x, float baseline, float size, int color, float maxWidth,
                      Typeface face, float spacing) {
        text.setTypeface(face);
        text.setTextSize(size);
        text.setLetterSpacing(spacing);
        text.setColor(color);
        c.drawText(fit(s, maxWidth), x, baseline, text);
    }

    protected String fit(String s, float maxWidth) {
        if (text.measureText(s) <= maxWidth) return s;
        int end = s.length();
        while (end > 0 && text.measureText(s.substring(0, end).trim() + "…") > maxWidth) end--;
        return s.substring(0, end).trim() + "…";
    }

    /** Texto de puntos que se encoge si no cabe; con letras no soportadas usa la fuente normal. */
    protected void dots(Canvas c, String s, float x, float y, float pitch, int color, float maxWidth) {
        String prepared = DotFont.prepare(s);
        if (!DotFont.supports(prepared)) {
            mono(c, s, x, y + pitch * 6.5f, pitch * 7, color, maxWidth);
            return;
        }
        float p = Math.min(pitch, maxWidth / Math.max(1, DotFont.columns(prepared)));
        fill.setColor(color);
        DotFont.draw(c, prepared, x, y + (pitch - p) * DotFont.ROWS / 2, p, fill);
    }

    protected void dot(Canvas c, float x, float y, float r, int color) {
        fill.setColor(color);
        c.drawCircle(x, y, r, fill);
    }

    protected void line(Canvas c, float x1, float y1, float x2, float y2) { c.drawLine(x1, y1, x2, y2, stroke); }

    // ---- Tarjetas ----

    protected void clock(Canvas c, CardData d, float w, float h) {
        float y = (h - 146) / 2, x = 6, room = w - 12;
        mono(c, d.weekday, x, y + 14, 14, onBackground, room);
        mono(c, d.day, x, y + 34, 14, onBackground, room);
        float pitch = Math.min(room / Math.max(23, DotFont.columns(d.time)), 9.8f);
        fill.setColor(onBackground);
        DotFont.draw(c, d.time, x, y + 50, pitch, fill);
        float base = y + 50 + pitch * 7 + 22;
        text.setTypeface(Typeface.MONOSPACE);
        text.setTextSize(13);
        text.setLetterSpacing(0.28f);
        text.setColor(onBackground);
        String greeting = fit(d.greeting, room - 16);
        c.drawText(greeting, x, base, text);
        dot(c, x + text.measureText(greeting) + 9, base - 4.5f, 4, accent);
    }

    protected void weather(Canvas c, CardData d, float w, float h) {
        card(c, w, h, cardColor);
        if (!d.weatherReady) {
            sky(c, PARTLY, 20, 24, 4.2f);
            wrap(c, d.weatherHint, 20, 118, 14, w - 40, 20, 4, onCard);
            return;
        }
        sky(c, d.skyKind, 20, 22, 4.6f);
        float right = Math.max(108, w * 0.46f);
        dots(c, d.temperature, right, 26, 4.8f, onCard, w - right - 16);
        mono(c, d.sky, right, 84, 11.5f, onCard, w - right - 14);
        mono(c, d.city, right, 102, 11.5f, mutedOnCard, w - right - 14);
        int n = d.hourly.length;
        if (n < 2) return;
        double min = d.hourly[0], max = min;
        for (double t : d.hourly) {
            min = Math.min(min, t);
            max = Math.max(max, t);
        }
        float top = h - 78, tall = 34, from = 22, span = w - 44;
        int points = Math.round(span / 4);
        for (int i = 0; i <= points; i++) {
            float at = (n - 1) * i / (float) points;
            int k = Math.min(n - 2, (int) at);
            double t = d.hourly[k] + (d.hourly[k + 1] - d.hourly[k]) * (at - k);
            float y = max - min < 0.5 ? top + tall / 2 : top + (float) ((max - t) / (max - min)) * tall;
            dot(c, from + span * i / points, y, 1.35f, onCard);
        }
        for (int i = 0; i < d.hourLabels.length; i++) {
            float x = from + span * i / (d.hourLabels.length - 1);
            text.setTypeface(Typeface.MONOSPACE);
            text.setTextSize(9);
            text.setLetterSpacing(0);
            float tw = text.measureText(d.hourLabels[i]);
            mono(c, d.hourLabels[i], Math.max(14, Math.min(w - 16 - tw, x - tw / 2)), h - 18, 9, mutedOnCard, 60);
        }
    }

    protected void sky(Canvas c, int kind, float x, float y, float p) {
        if (kind == SUN || kind == PARTLY) {
            float cx = x + (kind == SUN ? 7 : 9) * p, cy = y + (kind == SUN ? 7 : 5) * p, r = (kind == SUN ? 3.6f : 2.8f) * p;
            for (int i = 0; i < 16; i++) {
                double a = Math.PI * i / 8;
                dot(c, cx + (float) Math.cos(a) * r, cy + (float) Math.sin(a) * r, p * 0.4f, onCard);
            }
            for (int i = 0; i < 8; i++) {
                double a = Math.PI * i / 4;
                for (int k = 0; k < 2; k++) {
                    float at = r + (1.7f + k) * p;
                    dot(c, cx + (float) Math.cos(a) * at, cy + (float) Math.sin(a) * at, p * 0.36f, onCard);
                }
            }
            if (kind == SUN) return;
            fill.setColor(cardColor); // La nube tapa parte del sol.
            rect.set(x - p, y + 7 * p, x + 11 * p, y + 14 * p);
            c.drawRoundRect(rect, 3 * p, 3 * p, fill);
            cloud(c, x - 0.5f * p, y + 7.3f * p, p * 0.82f);
            return;
        }
        if (kind == MOON) {
            for (int row = 0; row < 11; row++) for (int col = 0; col < 11; col++) {
                double out = Math.hypot(col - 5, row - 5), in = Math.hypot(col - 8.2, row - 3.4);
                if (out <= 5.2 && in > 4.6) dot(c, x + (col + 1) * p, y + (row + 1) * p, p * 0.42f, onCard);
            }
            return;
        }
        cloud(c, x, y + 1.5f * p, p);
        float below = y + 10 * p;
        if (kind == FOG) {
            for (int row = 0; row < 2; row++) for (int i = 0; i < 11; i++)
                dot(c, x + (i + 1.5f) * p, below + row * 2 * p, p * 0.34f, mutedOnCard);
        } else if (kind == RAIN) {
            for (int i = 0; i < 4; i++) for (int k = 0; k < 3; k++)
                dot(c, x + (3 + i * 2.6f - k * 0.5f) * p, below + k * p, p * 0.36f, onCard);
        } else if (kind == SNOW) {
            for (int i = 0; i < 4; i++) for (int k = 0; k < 2; k++)
                dot(c, x + (2.6f + i * 2.6f + k * 1.2f) * p, below + k * 2 * p, p * 0.42f, onCard);
        } else if (kind == STORM) {
            float[][] bolt = {{7, 0}, {6.2f, 1}, {5.4f, 2}, {6.4f, 2}, {7.4f, 2}, {6.6f, 3}, {5.8f, 4}};
            for (float[] b : bolt) dot(c, x + b[0] * p, below + (b[1] - 0.4f) * p, p * 0.42f, accent);
        }
    }

    protected void cloud(Canvas c, float x, float y, float p) {
        for (int row = 0; row < CLOUD_DOTS.length; row++)
            for (int col = 0; col < CLOUD_DOTS[row].length(); col++)
                if (CLOUD_DOTS[row].charAt(col) == '#') dot(c, x + (col + 0.5f) * p, y + (row + 0.5f) * p, p * 0.42f, onCard);
    }

    protected void message(Canvas c, CardData d, float w, float h) {
        card(c, w, h, cardColor);
        dots(c, d.hello, 20, 22, 2.7f, onCard, w - 40);
        for (float x = 22; x < w - 60; x += 7) dot(c, x, 60, 0.9f, mutedOnCard);
        int lines = Math.max(1, (int) ((h - 98) / 20));
        wrap(c, d.phrase, 20, 88, 15, w - 40, 20, lines, onCard);
        for (int k = 0; k < 2; k++) for (int i = 0; i < 7; i++) {
            float x = w - 46 + k * 8 + (3 - Math.abs(3 - i)) * 4.2f;
            dot(c, x, h - 44 + i * 4.2f, 1.5f, k == 0 ? mutedOnCard : onCard);
        }
    }

    protected void wrap(Canvas c, String s, float x, float baseline, float size, float maxWidth, float leading,
                      int maxLines, int color) {
        text.setTypeface(Typeface.SANS_SERIF);
        text.setTextSize(size);
        text.setLetterSpacing(0);
        text.setColor(color);
        String[] words = s.trim().split("\\s+");
        int i = 0;
        for (int n = 0; n < maxLines && i < words.length; n++) {
            StringBuilder row = new StringBuilder(words[i++]);
            boolean last = n == maxLines - 1;
            while (i < words.length && (last || text.measureText(row + " " + words[i]) <= maxWidth))
                row.append(' ').append(words[i++]);
            c.drawText(fit(row.toString(), maxWidth), x, baseline + n * leading, text);
        }
    }

    protected void battery(Canvas c, CardData d, float w, float h) {
        card(c, w, h, lightCard);
        float y = (h - 84) / 2;
        mono(c, d.batteryTitle, 22, y + 11, 13, onLight, w - 90);
        dots(c, d.battery < 0 ? "--" : d.battery + "%", 22, y + 24, 4, onLight, w - 100);
        mono(c, d.batteryState, 22, y + 82, 11, onLight, w - 90);
        float p = 3.1f, left = w - 22 - 12 * p, top = (h - 27 * p) / 2;
        boolean low = d.battery >= 0 && d.battery <= 15;
        int filled = d.battery < 0 ? 0 : Math.round(d.battery / 100f * 22);
        for (int col = 4; col < 8; col++) dot(c, left + (col + 0.5f) * p, top + 0.5f * p, p * 0.4f, onLight);
        for (int row = 1; row < 27; row++) for (int col = 0; col < 12; col++) {
            boolean corner = (row == 1 || row == 26) && (col == 0 || col == 11);
            boolean edge = row == 1 || row == 26 || col == 0 || col == 11;
            boolean level = row >= 25 - filled && row < 25 && col >= 2 && col <= 9 && row >= 3;
            if (corner || !(edge || level)) continue;
            dot(c, left + (col + 0.5f) * p, top + (row + 0.5f) * p, p * 0.42f, level && low ? accent : onLight);
        }
    }

    protected void storage(Canvas c, CardData d, float w, float h) {
        card(c, w, h, cardColor);
        float y = (h - 78) / 2;
        mono(c, d.storageTitle, 20, y + 10, 12, onCard, w - 40);
        dots(c, d.storageUsed + "%", 20, y + 20, 3.4f, onCard, w - 40);
        int n = Math.round((w - 40) / 6);
        int on = Math.round(n * d.storageUsed / 100f);
        for (int row = 0; row < 2; row++) for (int i = 0; i < n; i++)
            dot(c, 22 + i * 6, y + 53 + row * 6, 1.9f, i < on ? (d.storageUsed >= 90 ? accent : onCard) : faint);
        mono(c, d.storageDetail, 20, y + 78, 10.5f, mutedOnCard, w - 40);
    }

    protected void agenda(Canvas c, CardData d, float w, float h, Map<String, RectF> hits) {
        card(c, w, h, cardColor);
        mono(c, d.agendaTitle, 18, 28, 13, onCard, w - 36);
        if (d.events.isEmpty()) {
            wrap(c, d.agendaHint, 18, 60, 14, w - 80, 19, 3, mutedOnCard);
        } else {
            int rows = Math.min(d.events.size(), Math.max(1, (int) ((h - 44) / 28)));
            for (int i = 0; i < rows; i++) {
                CardData.Event e = d.events.get(i);
                float y = 58 + i * 28;
                dot(c, 21, y - 4.5f, 2.4f, i == 0 ? accent : onCard);
                mono(c, e.time, 31, y, 12, onCard, 56);
                boolean besideButton = y > h - 56;
                sans(c, e.title, 86, y, 13, onCard, w - 86 - (besideButton ? 58 : 16));
                hits.put("event:" + i, new RectF(0, y - 19, w - (besideButton ? 56 : 0), y + 9));
            }
        }
        float cx = w - 32, cy = h - 30;
        dot(c, cx, cy, 17, strong);
        stroke.setColor(onStrong);
        stroke.setStrokeWidth(1.8f);
        line(c, cx - 6, cy, cx + 6, cy);
        line(c, cx, cy - 6, cx, cy + 6);
        hits.put("event_new", new RectF(cx - 24, cy - 24, w, h));
    }

    protected void usage(Canvas c, CardData d, float w, float h) {
        card(c, w, h, cardColor);
        mono(c, d.usageTitle, 20, 26, 12, onCard, w - 40);
        if (d.usageDays.length == 0) {
            wrap(c, d.usageHint, 20, 58, 14, w - 40, 19, 4, mutedOnCard);
            return;
        }
        dots(c, d.usageToday, 20, 36, 3.2f, onCard, w - 40);
        long max = 1;
        for (long v : d.usageDays) max = Math.max(max, v);
        int n = d.usageDays.length;
        float slot = (w - 40) / n, bottom = h - 24, room = bottom - 68;
        for (int i = 0; i < n; i++) {
            float tall = Math.max(3, room * d.usageDays[i] / max), cx = 20 + slot * (i + 0.5f), half = Math.min(9, slot * 0.36f);
            fill.setColor(i == n - 1 ? strong : faint);
            rect.set(cx - half, bottom - tall, cx + half, bottom);
            c.drawRoundRect(rect, 2.5f, 2.5f, fill);
            text.setTypeface(Typeface.MONOSPACE);
            text.setTextSize(9);
            text.setLetterSpacing(0);
            mono(c, d.dayLetters[i], cx - text.measureText(d.dayLetters[i]) / 2, h - 10, 9, i == n - 1 ? onCard : mutedOnCard, 30);
        }
    }

    protected void music(Canvas c, CardData d, float w, float h, Map<String, RectF> hits) {
        card(c, w, h, cardColor);
        mono(c, d.musicTitle, 20, 26, 12, onCard, w - 52);
        dot(c, w - 24, 22, 3.6f, d.playing ? accent : faint);
        float cy = h / 2 + 14, gap = Math.min(64, w / 4);
        dot(c, w / 2, cy, 24, strong);
        if (d.playing) {
            fill.setColor(onStrong);
            rect.set(w / 2 - 7, cy - 8, w / 2 - 2, cy + 8);
            c.drawRoundRect(rect, 1, 1, fill);
            rect.set(w / 2 + 2, cy - 8, w / 2 + 7, cy + 8);
            c.drawRoundRect(rect, 1, 1, fill);
        } else {
            triangle(c, w / 2 - 6, cy, 15, 9, onStrong);
        }
        for (int side = -1; side <= 1; side += 2) {
            float x = w / 2 + side * gap;
            triangle(c, x - side * 6, cy, side * 11, 7.5f, onCard);
            fill.setColor(onCard);
            rect.set(x + side * 6 - 1.2f, cy - 7.5f, x + side * 6 + 1.2f, cy + 7.5f);
            c.drawRoundRect(rect, 0.5f, 0.5f, fill);
        }
        hits.put("music_prev", new RectF(0, 36, w / 2 - gap / 2, h));
        hits.put("music_play", new RectF(w / 2 - gap / 2, 36, w / 2 + gap / 2, h));
        hits.put("music_next", new RectF(w / 2 + gap / 2, 36, w, h));
    }

    protected void triangle(Canvas c, float x, float cy, float length, float half, int color) {
        path.reset();
        path.moveTo(x, cy - half);
        path.lineTo(x + length, cy);
        path.lineTo(x, cy + half);
        path.close();
        fill.setColor(color);
        c.drawPath(path, fill);
    }

    protected void toggles(Canvas c, CardData d, float w, float h, Map<String, RectF> hits) {
        String[] names = {"wifi", "bluetooth", "torch", "location", "volume", "rotation"};
        boolean[] on = {d.wifi, d.bluetooth, d.torch, d.location, false, d.rotation};
        int cols = w >= 460 ? 6 : 3, rows = 6 / cols;
        float slotW = w / cols, slotH = h / rows, r = Math.min(34, Math.min(slotW, slotH) / 2 - 6);
        for (int i = 0; i < names.length; i++) {
            float cx = slotW * (i % cols + 0.5f), cy = slotH * (i / cols + 0.5f);
            dot(c, cx, cy, r, on[i] ? lightCard : cardColor);
            int color = on[i] ? onLight : onCard;
            c.save();
            c.translate(cx, cy);
            c.scale(r / 34, r / 34);
            stroke.setColor(color);
            stroke.setStrokeWidth(2.2f);
            icon(c, names[i], color);
            c.restore();
            hits.put("toggle:" + names[i], new RectF(cx - slotW / 2, cy - slotH / 2, cx + slotW / 2, cy + slotH / 2));
        }
    }

    protected void icon(Canvas c, String name, int color) {
        switch (name) {
            case "wifi":
                dot(c, 0, 8, 2, color);
                for (int i = 1; i <= 3; i++) {
                    float r = i * 5.4f;
                    rect.set(-r, 8 - r, r, 8 + r);
                    c.drawArc(rect, 225, 90, false, stroke);
                }
                break;
            case "bluetooth":
                path.reset();
                path.moveTo(-6, -5.5f);
                path.lineTo(6, 5.5f);
                path.lineTo(0, 11);
                path.lineTo(0, -11);
                path.lineTo(6, -5.5f);
                path.lineTo(-6, 5.5f);
                c.drawPath(path, stroke);
                break;
            case "torch":
                path.reset();
                path.moveTo(-6, -11);
                path.lineTo(6, -11);
                path.lineTo(6, -6);
                path.lineTo(3.5f, -2);
                path.lineTo(3.5f, 11);
                path.lineTo(-3.5f, 11);
                path.lineTo(-3.5f, -2);
                path.lineTo(-6, -6);
                path.close();
                c.drawPath(path, stroke);
                line(c, -6, -6.5f, 6, -6.5f);
                line(c, 0, 1, 0, 4);
                break;
            case "location":
                path.reset();
                path.moveTo(-6.2f, 0.4f);
                path.lineTo(0, 11);
                path.lineTo(6.2f, 0.4f);
                c.drawPath(path, stroke);
                rect.set(-7.2f, -11, 7.2f, 3.4f);
                c.drawArc(rect, 150, 240, false, stroke);
                dot(c, 0, -3.8f, 2.3f, color);
                break;
            case "volume":
                path.reset();
                path.moveTo(-10, -4);
                path.lineTo(-6, -4);
                path.lineTo(0, -9);
                path.lineTo(0, 9);
                path.lineTo(-6, 4);
                path.lineTo(-10, 4);
                path.close();
                c.drawPath(path, stroke);
                rect.set(-4, -5, 6, 5);
                c.drawArc(rect, -45, 90, false, stroke);
                rect.set(-8, -10, 12, 10);
                c.drawArc(rect, -45, 90, false, stroke);
                break;
            default: // rotation
                c.save();
                c.rotate(-45);
                rect.set(-5, -8, 5, 8);
                c.drawRoundRect(rect, 2, 2, stroke);
                c.restore();
                rect.set(-13, -13, 13, 13);
                c.drawArc(rect, 200, 50, false, stroke);
                c.drawArc(rect, 20, 50, false, stroke);
        }
    }
}
