package app.sobrio.launcher;

import android.content.Context;
import android.view.View;
import android.view.ViewGroup;

import java.util.ArrayList;
import java.util.List;

/** Reparte las tarjetas en columnas; la proporción de cada una se mantiene al girar o cambiar de tablet. */
final class CardBoard extends ViewGroup {
    private final int columns, gap;
    private List<Logic.Card> cards = new ArrayList<>();
    private int[][] places = new int[0][];
    private int[] heights = new int[0];
    private int columnWidth, left;
    /** Casilla máxima de la cuadrícula de cristal; 0 en el estilo de puntos, de alto libre. */
    private final int cell;

    CardBoard(Context context, int columns, int gap, int cell) {
        super(context);
        this.columns = columns;
        this.gap = gap;
        this.cell = cell;
    }

    void setCards(List<Logic.Card> cards) {
        this.cards = cards;
        requestLayout();
    }

    CardFrame frame(String key) {
        for (int i = 0; i < getChildCount(); i++) {
            CardFrame frame = (CardFrame) getChildAt(i);
            if (frame.key.equals(key)) return frame;
        }
        return null;
    }

    private int widthOf(int span) { return columnWidth * span + gap * (span - 1); }

    @Override protected void onMeasure(int widthSpec, int heightSpec) {
        int width = MeasureSpec.getSize(widthSpec), n = cards.size();
        columnWidth = Math.max(1, (width - gap * (columns - 1)) / columns);
        if (cell > 0) columnWidth = Math.min(cell, columnWidth);
        left = (width - widthOf(columns)) / 2;
        int[] spans = new int[n];
        heights = new int[n];
        for (int i = 0; i < n; i++) {
            spans[i] = cards.get(i).span;
            int rows = Logic.rows(cards.get(i).height);
            heights[i] = cell > 0 ? rows * columnWidth + (rows - 1) * gap
                    : Math.round(cards.get(i).height * columnWidth / CardArt.WIDTH);
        }
        places = Logic.pack(spans, heights, columns, gap);
        for (int i = 0; i < n; i++) {
            View child = frame(cards.get(i).type);
            if (child != null) child.measure(MeasureSpec.makeMeasureSpec(widthOf(places[i][2]), MeasureSpec.EXACTLY),
                    MeasureSpec.makeMeasureSpec(heights[i], MeasureSpec.EXACTLY));
        }
        int height = places[n][1];
        // Con pocas tarjetas ocupa toda la pantalla, para que el fondo responda al toque.
        if (MeasureSpec.getMode(heightSpec) == MeasureSpec.EXACTLY) height = Math.max(height, MeasureSpec.getSize(heightSpec));
        setMeasuredDimension(width, height);
    }

    @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
        for (int i = 0; i < cards.size() && i < heights.length; i++) {
            View child = frame(cards.get(i).type);
            if (child == null) continue;
            int x = left + places[i][0] * (columnWidth + gap), y = places[i][1];
            child.layout(x, y, x + widthOf(places[i][2]), y + heights[i]);
        }
    }
}
