package app.sobrio.launcher;

import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Shader;
import android.graphics.Typeface;

/** Las mismas tarjetas con aspecto de cristal: translúcidas, borde fino y letra ligera. */
final class GlassArt extends CardArt {
    private static final Typeface LIGHT = Typeface.create("sans-serif-light", 0);
    private static final Typeface MEDIUM = Typeface.create("sans-serif-medium", 0);

    private final boolean dark;

    GlassArt(boolean dark, int accent) {
        super(dark ? 0x30DCE8F5 : 0x66FFFFFF, dark ? 0xFFF1F5F9 : 0xFF14202C, dark ? 0xFFAEBBC8 : 0xFF4C5A68,
                dark ? 0xFFE3EAF1 : 0xFF1D2B39, dark ? 0xFF14202C : 0xFFF1F5F9, dark ? 0xFFF1F5F9 : 0xFF14202C, accent);
        this.dark = dark;
        strong = dark ? 0xFFE9EFF5 : 0xFF1D2B39;
        onStrong = dark ? 0xFF14202C : 0xFFF1F5F9;
        faint = dark ? 0x4DDCE8F5 : 0x40203040;
    }

    @Override protected int referenceHeight(String type) {
        switch (type) {
            case "clock": case "weather": case "calendar": return 240;
            case "time": return 110;
            default: return height(type);
        }
    }

    @Override protected void card(Canvas c, float w, float h, int color) {
        fill.setColor(0xFFFFFFFF);
        fill.setShader(new LinearGradient(0, 0, w * 0.35f, h, dark ? 0x3DDCE8F5 : 0x99FFFFFF,
                dark ? 0x14DCE8F5 : 0x59FFFFFF, Shader.TileMode.CLAMP));
        rect.set(0.6f, 0.6f, w - 0.6f, h - 0.6f);
        c.drawRoundRect(rect, 26, 26, fill);
        fill.setShader(null);
        stroke.setColor(dark ? 0x47E8F1FA : 0xB3FFFFFF);
        stroke.setStrokeWidth(1);
        c.drawRoundRect(rect, 26, 26, stroke);
    }

    @Override protected void mono(Canvas c, String s, float x, float baseline, float size, int color, float maxWidth) {
        type(c, s, x, baseline, size, color, maxWidth, MEDIUM, 0.02f);
    }

    @Override protected void dots(Canvas c, String s, float x, float y, float pitch, int color, float maxWidth) {
        float size = pitch * 9;
        text.setTypeface(LIGHT);
        text.setLetterSpacing(0);
        text.setTextSize(size);
        size = Math.min(size, size * maxWidth / Math.max(1, text.measureText(s)));
        type(c, s, x, y + pitch * 3.5f + size * 0.36f, size, color, maxWidth + 1, LIGHT, 0);
    }

    private void centered(Canvas c, String s, float x, float baseline, float size, int color, Typeface face) {
        text.setTypeface(face);
        text.setTextSize(size);
        text.setLetterSpacing(0);
        text.setColor(color);
        c.drawText(s, x - text.measureText(s) / 2, baseline, text);
    }

    /** Reloj de agujas; las marcas siguen la forma de la tarjeta. */
    @Override protected void clock(Canvas c, CardData d, float w, float h) {
        card(c, w, h, cardColor);
        float cx = w / 2, cy = h / 2, r = Math.min(w, h) / 2 - 13;
        for (int i = 0; i < 60; i++) {
            double a = Math.PI * i / 30, cos = Math.cos(a), sin = Math.sin(a);
            double reach = r / Math.pow(Math.pow(Math.abs(cos), 5) + Math.pow(Math.abs(sin), 5), 0.2);
            boolean hour = i % 5 == 0;
            float from = (float) (reach - (hour ? 13 : 9));
            stroke.setColor(hour ? onCard : mutedOnCard);
            stroke.setStrokeWidth(hour ? 2 : 1);
            line(c, cx + (float) cos * from, cy + (float) sin * from, cx + (float) (cos * reach), cy + (float) (sin * reach));
        }
        centered(c, "12", cx, cy - r + 42, 25, onCard, MEDIUM);
        centered(c, "6", cx, cy + r - 24, 25, onCard, MEDIUM);
        centered(c, "3", cx + r - 31, cy + 9, 25, onCard, MEDIUM);
        centered(c, "9", cx - r + 31, cy + 9, 25, onCard, MEDIUM);
        centered(c, d.shortDate, cx, cy - r + 60, 13, mutedOnCard, MEDIUM);
        double minute = Math.PI * d.minute / 30, hour = Math.PI * (d.hour % 12 + d.minute / 60.0) / 6;
        hand(c, cx, cy, hour, r * 0.5f, 6.5f);
        hand(c, cx, cy, minute, r * 0.78f, 4.5f);
        dot(c, cx, cy, 6, onCard);
        dot(c, cx, cy, 2.4f, accent);
    }

    private void hand(Canvas c, float cx, float cy, double angle, float length, float width) {
        float x = (float) Math.sin(angle), y = (float) -Math.cos(angle);
        stroke.setColor(onCard);
        stroke.setStrokeWidth(2.2f);
        line(c, cx, cy, cx + x * 14, cy + y * 14);
        stroke.setStrokeWidth(width);
        line(c, cx + x * 16, cy + y * 16, cx + x * length, cy + y * length);
    }

    @Override protected void extra(Canvas c, String type, CardData d, float w, float h) {
        card(c, w, h, cardColor);
        if (type.equals("calendar")) calendar(c, d, w, h);
        else if (type.equals("time")) time(c, d, w, h);
    }

    private void time(Canvas c, CardData d, float w, float h) {
        centered(c, d.time, w / 2, h / 2 + 14, Math.min(56, w / 3.6f), onCard, LIGHT);
        centered(c, d.shortDate, w / 2, h / 2 + 36, 13, mutedOnCard, MEDIUM);
    }

    private void calendar(Canvas c, CardData d, float w, float h) {
        mono(c, d.monthTitle, 20, 32, 15, onCard, w - 40);
        if (d.weekLetters.length < 7) return;
        int rows = Math.max(5, (d.monthOffset + d.monthDays + 6) / 7);
        float slot = (w - 28) / 7, top = 56, row = (h - top - 18) / rows;
        for (int i = 0; i < 7; i++) centered(c, d.weekLetters[i], 14 + slot * (i + 0.5f), top, 10.5f, mutedOnCard, MEDIUM);
        for (int day = 1; day <= d.monthDays; day++) {
            int at = d.monthOffset + day - 1;
            float x = 14 + slot * (at % 7 + 0.5f), y = top + row * (at / 7 + 0.5f) + 4;
            boolean today = day == d.monthToday;
            if (today) {
                fill.setColor(strong);
                float half = Math.min(13, Math.min(slot, row) * 0.48f);
                rect.set(x - half, y - half, x + half, y + half);
                c.drawRoundRect(rect, 6, 6, fill);
            }
            centered(c, String.valueOf(day), x, y + 4.5f, 12.5f, today ? onStrong : onCard, today ? MEDIUM : Typeface.SANS_SERIF);
        }
    }

    @Override protected void weather(Canvas c, CardData d, float w, float h) {
        card(c, w, h, cardColor);
        if (!d.weatherReady) {
            sky(c, PARTLY, 20, 24, 3.6f);
            wrap(c, d.weatherHint, 20, 118, 15, w - 40, 21, 4, onCard);
            return;
        }
        mono(c, d.city, 20, 36, 16, onCard, w - 40);
        type(c, d.temperature, 18, 96, 60, onCard, w - 100, LIGHT, 0);
        sky(c, d.skyKind, w - 74, 50, 3.7f);
        mono(c, d.sky, 20, 128, 14, onCard, w - 40);
        if (h > 200) mono(c, d.range, 20, 148, 12.5f, mutedOnCard, w - 40);
        int n = d.hourly.length;
        if (n < 2 || h < 215) return;
        double min = d.hourly[0], max = min;
        for (double t : d.hourly) {
            min = Math.min(min, t);
            max = Math.max(max, t);
        }
        float top = h - 72, tall = 26, from = 22, span = w - 44;
        path.reset();
        for (int i = 0; i < n; i++) {
            float x = from + span * i / (n - 1);
            float y = max - min < 0.5 ? top + tall / 2 : top + (float) ((max - d.hourly[i]) / (max - min)) * tall;
            if (i == 0) path.moveTo(x, y);
            else path.lineTo(x, y);
        }
        stroke.setColor(onCard);
        stroke.setStrokeWidth(2);
        c.drawPath(path, stroke);
        int last = d.hourLabels.length - 1;
        for (int i = 0; i <= last; i += 2) {
            text.setTypeface(MEDIUM);
            text.setTextSize(10.5f);
            text.setLetterSpacing(0);
            float half = text.measureText(d.hourLabels[i]) / 2;
            float x = Math.max(18 + half, Math.min(w - 18 - half, from + span * i / last));
            centered(c, d.hourLabels[i], x, h - 18, 10.5f, mutedOnCard, MEDIUM);
        }
    }

    /** Símbolos llenos en vez de puntos; ocupan unas 15 x 15 veces p. */
    @Override protected void sky(Canvas c, int kind, float x, float y, float p) {
        if (kind == SUN || kind == PARTLY) {
            float cx = x + (kind == SUN ? 7 : 9.5f) * p, cy = y + (kind == SUN ? 7 : 4.5f) * p, r = (kind == SUN ? 3.4f : 2.7f) * p;
            dot(c, cx, cy, r, onCard);
            stroke.setColor(onCard);
            stroke.setStrokeWidth(p * 0.6f);
            for (int i = 0; i < 8; i++) {
                float cos = (float) Math.cos(Math.PI * i / 4), sin = (float) Math.sin(Math.PI * i / 4);
                line(c, cx + cos * (r + 1.4f * p), cy + sin * (r + 1.4f * p), cx + cos * (r + 2.7f * p), cy + sin * (r + 2.7f * p));
            }
            if (kind == PARTLY) cloudShape(c, x, y + 6 * p, p, mutedOnCard);
            return;
        }
        if (kind == MOON) {
            moon(c, x + 7 * p, y + 7 * p, 5 * p);
            return;
        }
        cloudShape(c, x, y + 1.5f * p, p, onCard);
        stroke.setColor(kind == STORM ? accent : onCard);
        stroke.setStrokeWidth(p * 0.7f);
        float below = y + 11.2f * p;
        if (kind == FOG) {
            line(c, x + 2 * p, below, x + 12 * p, below);
            line(c, x + 3.5f * p, below + 2 * p, x + 10.5f * p, below + 2 * p);
        } else if (kind == RAIN) {
            for (int i = 0; i < 3; i++) line(c, x + (4.5f + i * 3) * p, below, x + (3.7f + i * 3) * p, below + 2.6f * p);
        } else if (kind == SNOW) {
            for (int i = 0; i < 3; i++) dot(c, x + (4 + i * 3) * p, below + (i % 2 == 0 ? 0.4f : 2) * p, p * 0.7f, onCard);
        } else if (kind == STORM) {
            line(c, x + 7.6f * p, below - 0.6f * p, x + 6.2f * p, below + 1.4f * p);
            line(c, x + 6.2f * p, below + 1.4f * p, x + 8 * p, below + 1.4f * p);
            line(c, x + 8 * p, below + 1.4f * p, x + 6.6f * p, below + 3.4f * p);
        }
    }

    private void moon(Canvas c, float cx, float cy, float r) {
        path.reset();
        double tip = Math.toRadians(70);
        for (int i = 0; i <= 30; i++) {
            double a = tip + (2 * Math.PI - 2 * tip) * i / 30;
            float x = cx + (float) Math.cos(a) * r, y = cy + (float) Math.sin(a) * r;
            if (i == 0) path.moveTo(x, y);
            else path.lineTo(x, y);
        }
        // Círculo interior desplazado, que pasa por las dos puntas.
        double shift = r * 0.55, tx = Math.cos(tip) * r - shift, ty = Math.sin(tip) * r;
        double inner = Math.hypot(tx, ty), start = Math.atan2(-ty, tx);
        if (start < 0) start += 2 * Math.PI;
        double end = 2 * Math.PI - start;
        for (int i = 0; i <= 30; i++) {
            double a = start + (end - start) * i / 30;
            path.lineTo(cx + (float) (shift + Math.cos(a) * inner), cy + (float) (Math.sin(a) * inner));
        }
        path.close();
        fill.setColor(onCard);
        c.drawPath(path, fill);
    }

    private void cloudShape(Canvas c, float x, float y, float p, int color) {
        dot(c, x + 4 * p, y + 5 * p, 2.7f * p, color);
        dot(c, x + 7.4f * p, y + 3.6f * p, 3.6f * p, color);
        dot(c, x + 10.8f * p, y + 5.4f * p, 2.3f * p, color);
        fill.setColor(color);
        rect.set(x + 1.4f * p, y + 4.6f * p, x + 13 * p, y + 7.8f * p);
        c.drawRoundRect(rect, 1.6f * p, 1.6f * p, fill);
    }

    @Override protected void battery(Canvas c, CardData d, float w, float h) {
        card(c, w, h, cardColor);
        float r = 34, cx = w - 24 - r, cy = h / 2;
        mono(c, d.batteryTitle, 20, cy - 26, 12, mutedOnCard, w - 120);
        type(c, d.battery < 0 ? "--" : d.battery + "%", 19, cy + 15, 38, onCard, w - 115, LIGHT, 0);
        mono(c, d.batteryState, 20, cy + 36, 12, mutedOnCard, w - 120);
        stroke.setStrokeWidth(8);
        rect.set(cx - r, cy - r, cx + r, cy + r);
        stroke.setColor(faint);
        c.drawArc(rect, -90, 360, false, stroke);
        if (d.battery <= 0) return;
        stroke.setColor(d.battery <= 15 ? accent : onCard);
        c.drawArc(rect, -90, 3.6f * d.battery, false, stroke);
    }
}
