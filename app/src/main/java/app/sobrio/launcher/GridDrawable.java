package app.sobrio.launcher;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;

/** Fondo del estilo de cristal: degradado y cuadrícula fina, sin ninguna imagen en memoria. */
final class GridDrawable extends Drawable {
    private final int start, end, line;
    private final float step, thickness;
    private final Paint paint = new Paint();
    private Shader gradient;

    /** line = 0 no dibuja la cuadrícula. */
    GridDrawable(int start, int end, int line, float density) {
        this.start = start;
        this.end = end;
        this.line = line;
        step = 72 * density;
        thickness = Math.max(1, density * 0.8f);
    }

    @Override protected void onBoundsChange(Rect b) {
        gradient = new LinearGradient(b.left, b.top, b.right, b.bottom, start, end, Shader.TileMode.CLAMP);
    }

    @Override public void draw(Canvas canvas) {
        Rect b = getBounds();
        paint.setColor(0xFFFFFFFF);
        paint.setShader(gradient);
        canvas.drawRect(b, paint);
        paint.setShader(null);
        if (line == 0) return;
        paint.setColor(line);
        for (float x = b.left + step / 2; x < b.right; x += step) canvas.drawRect(x, b.top, x + thickness, b.bottom, paint);
        for (float y = b.top + step / 3; y < b.bottom; y += step) canvas.drawRect(b.left, y, b.right, y + thickness, paint);
    }

    @Override public void setAlpha(int alpha) {}
    @Override public void setColorFilter(ColorFilter filter) {}
    @Override public int getOpacity() { return PixelFormat.OPAQUE; }
}
