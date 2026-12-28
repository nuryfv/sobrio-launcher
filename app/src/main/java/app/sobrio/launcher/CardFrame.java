package app.sobrio.launcher;

import android.appwidget.AppWidgetHostView;
import android.content.Context;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.widget.FrameLayout;

/** Marco de una tarjeta o widget: detecta la pulsación larga y bloquea los toques al editar. */
final class CardFrame extends FrameLayout {
    interface Listener {
        void onSelect(String key);
        void onHold(String key);
    }

    final String key;
    private final Listener listener;
    private final int slop;
    private boolean editing, held;
    private float x, y;
    private final Runnable hold = new Runnable() {
        @Override public void run() {
            held = true;
            listener.onHold(key);
        }
    };

    CardFrame(Context context, String key, Listener listener) {
        super(context);
        this.key = key;
        this.listener = listener;
        slop = ViewConfiguration.get(context).getScaledTouchSlop();
    }

    void setEditing(boolean editing) { this.editing = editing; }

    @Override public boolean dispatchTouchEvent(MotionEvent event) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                held = false;
                x = event.getX();
                y = event.getY();
                if (editing) return true;
                postDelayed(hold, ViewConfiguration.getLongPressTimeout());
                // Una lista dentro de un widget tiene prioridad para desplazarse.
                if (SwipeFrame.canScroll(this, x, y, 1) || SwipeFrame.canScroll(this, x, y, -1))
                    getParent().requestDisallowInterceptTouchEvent(true);
                break;
            case MotionEvent.ACTION_MOVE:
                if (Math.hypot(event.getX() - x, event.getY() - y) > slop) {
                    removeCallbacks(hold);
                    x = Float.NEGATIVE_INFINITY; // Ya no cuenta como toque.
                }
                break;
            case MotionEvent.ACTION_UP:
                removeCallbacks(hold);
                if (editing && !held && x >= 0) listener.onSelect(key);
                break;
            case MotionEvent.ACTION_CANCEL:
                removeCallbacks(hold);
                break;
            default:
        }
        if (held) {
            if (event.getActionMasked() == MotionEvent.ACTION_CANCEL) return true;
            MotionEvent cancel = MotionEvent.obtain(event);
            cancel.setAction(MotionEvent.ACTION_CANCEL);
            super.dispatchTouchEvent(cancel);
            cancel.recycle();
            return true;
        }
        if (editing) return true;
        super.dispatchTouchEvent(event);
        return true;
    }

    @Override protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        removeCallbacks(hold);
    }

    @Override protected void onSizeChanged(int w, int h, int oldW, int oldH) {
        super.onSizeChanged(w, h, oldW, oldH);
        View child = getChildCount() > 0 ? getChildAt(0) : null;
        if (!(child instanceof AppWidgetHostView)) return;
        float density = getResources().getDisplayMetrics().density;
        final int wDp = Math.round(w / density), hDp = Math.round(h / density);
        final AppWidgetHostView widget = (AppWidgetHostView) child;
        post(new Runnable() {
            @Override public void run() {
                try {
                    widget.updateAppWidgetSize(null, wDp, hDp, wDp, hDp);
                } catch (RuntimeException ignored) {
                    // El widget fue desinstalado mientras se medía.
                }
            }
        });
    }
}
