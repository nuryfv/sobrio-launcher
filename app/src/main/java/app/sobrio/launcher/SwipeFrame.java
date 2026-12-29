package app.sobrio.launcher;

import android.content.Context;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;

/** Contenedor que detecta deslizamientos verticales sin estorbar a sus hijos. */
final class SwipeFrame extends FrameLayout {
    interface Listener {
        /** @return true si el gesto se usó y los hijos deben soltarlo. */
        boolean onSwipe(boolean up, float startX, float startY);
        boolean onSwipeSide(boolean toLeft, float startX, float startY);
    }

    private final float threshold;
    private Listener listener;
    private float startX, startY;
    private boolean tracking, consumed;

    SwipeFrame(Context context) {
        super(context);
        threshold = 28 * getResources().getDisplayMetrics().density;
    }

    /** Busca bajo el dedo algo que todavía pueda desplazarse en esa dirección. */
    static boolean canScroll(View view, float x, float y, int direction) { return canScroll(view, x, y, direction, false); }

    static boolean canScroll(View view, float x, float y, int direction, boolean sideways) {
        if (view.getVisibility() != View.VISIBLE) return false;
        if (sideways ? view.canScrollHorizontally(direction) : view.canScrollVertically(direction)) return true;
        if (!(view instanceof ViewGroup)) return false;
        ViewGroup group = (ViewGroup) view;
        for (int i = group.getChildCount() - 1; i >= 0; i--) {
            View child = group.getChildAt(i);
            float cx = x + view.getScrollX() - child.getLeft(), cy = y + view.getScrollY() - child.getTop();
            if (cx >= 0 && cy >= 0 && cx < child.getWidth() && cy < child.getHeight() && canScroll(child, cx, cy, direction, sideways))
                return true;
        }
        return false;
    }

    void setListener(Listener listener) { this.listener = listener; }

    /** Ignora el resto del gesto actual (por ejemplo, tras una pulsación larga). */
    void stopTracking() { tracking = false; }

    @Override public boolean dispatchTouchEvent(MotionEvent event) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                startX = event.getX();
                startY = event.getY();
                tracking = true;
                consumed = false;
                break;
            case MotionEvent.ACTION_POINTER_DOWN:
                tracking = false;
                break;
            case MotionEvent.ACTION_MOVE:
                if (consumed) return true;
                float dx = Math.abs(event.getX() - startX);
                float dy = event.getY() - startY;
                if (tracking && Math.max(dx, Math.abs(dy)) > threshold) {
                    tracking = false;
                    boolean vertical = Math.abs(dy) > 1.5f * dx, side = dx > 1.5f * Math.abs(dy);
                    if (listener != null && (vertical && listener.onSwipe(dy < 0, startX, startY)
                            || side && listener.onSwipeSide(event.getX() < startX, startX, startY))) {
                        consumed = true;
                        MotionEvent cancel = MotionEvent.obtain(event);
                        cancel.setAction(MotionEvent.ACTION_CANCEL);
                        super.dispatchTouchEvent(cancel);
                        cancel.recycle();
                        return true;
                    }
                }
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                tracking = false;
                if (consumed) {
                    consumed = false;
                    return true;
                }
                break;
            default:
                if (consumed) return true;
        }
        return super.dispatchTouchEvent(event);
    }
}
