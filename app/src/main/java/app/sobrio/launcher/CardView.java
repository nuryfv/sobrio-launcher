package app.sobrio.launcher;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.RectF;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;

import java.util.Map;

/** Una tarjeta propia. Android guarda el dibujo, así que no gasta nada mientras no cambie. */
final class CardView extends View {
    interface Listener { void onCardTap(String type, String zone); }

    final String type;
    private final CardArt art;
    private final CardData data;
    private final Listener listener;
    private final Map<String, RectF> hits = CardArt.newHits();
    private float downX, downY;

    CardView(Context context, String type, CardArt art, CardData data, Listener listener) {
        super(context);
        this.type = type;
        this.art = art;
        this.data = data;
        this.listener = listener;
        setClickable(true);
        setFocusable(true);
    }

    @Override protected void onDraw(Canvas canvas) {
        art.draw(canvas, type, data, getWidth(), getHeight(), hits);
    }

    @Override public boolean onTouchEvent(MotionEvent event) {
        if (event.getActionMasked() == MotionEvent.ACTION_DOWN) {
            downX = event.getX();
            downY = event.getY();
        }
        return super.onTouchEvent(event);
    }

    @Override public boolean performClick() {
        super.performClick();
        String zone = "";
        for (Map.Entry<String, RectF> hit : hits.entrySet())
            if (hit.getValue().contains(downX, downY)) zone = hit.getKey();
        if (!zone.isEmpty()) performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
        listener.onCardTap(type, zone);
        return true;
    }
}
