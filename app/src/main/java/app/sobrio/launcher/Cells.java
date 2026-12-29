package app.sobrio.launcher;

import android.content.Context;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Crea y rellena la casilla de una app según el estilo elegido. */
final class Cells {
    static final class Holder {
        ImageView icon;
        TextView label;
    }

    private final Context context;
    private final Palette palette;
    private final AppRepo repo;
    private final float density;
    private final boolean showIcon, showText;
    private final int iconPx, textSize, look;
    private final ColorMatrixColorFilter gray;

    /** Ancho cómodo de cada casilla, en dp. */
    final int widthDp;

    Cells(Context context, Config config, Palette palette, AppRepo repo) {
        this.context = context;
        this.palette = palette;
        this.repo = repo;
        density = context.getResources().getDisplayMetrics().density;
        showIcon = !config.is("style", "text");
        showText = !config.is("style", "icons");
        int iconDp = config.num("icon_size");
        iconPx = dp(iconDp);
        look = config.is("home_style", "classic") || !config.bool("mono_icons") ? AppRepo.NORMAL
                : palette.glass ? palette.dark ? AppRepo.GLASS : AppRepo.GLASS_LIGHT
                : palette.dark ? AppRepo.LIGHT : AppRepo.DARK;
        textSize = config.num("text_size");
        if (!showIcon) widthDp = textSize * 13;
        else if (!showText) widthDp = iconDp + 36;
        else widthDp = Math.max(iconDp + 40, textSize * 7);
        if (config.bool("grayscale")) {
            ColorMatrix matrix = new ColorMatrix();
            matrix.setSaturation(0);
            gray = new ColorMatrixColorFilter(matrix);
        } else {
            gray = null;
        }
    }

    private int dp(float value) { return Math.round(value * density); }

    View create(boolean centered) {
        LinearLayout cell = new LinearLayout(context);
        cell.setOrientation(LinearLayout.VERTICAL);
        cell.setGravity(centered || showIcon ? Gravity.CENTER : Gravity.START | Gravity.CENTER_VERTICAL);
        int side = dp(showIcon ? 6 : 14);
        cell.setPadding(side, dp(12), side, dp(12));
        cell.setMinimumHeight(dp(48));
        cell.setBackground(palette.touch(dp(16)));

        Holder holder = new Holder();
        if (showIcon) {
            holder.icon = new ImageView(context);
            holder.icon.setColorFilter(gray);
            cell.addView(holder.icon, new LinearLayout.LayoutParams(iconPx, iconPx));
        }
        if (showText) {
            holder.label = new TextView(context);
            holder.label.setTextColor(palette.text);
            holder.label.setTextSize(TypedValue.COMPLEX_UNIT_SP, textSize);
            holder.label.setSingleLine(true);
            holder.label.setEllipsize(TextUtils.TruncateAt.END);
            holder.label.setGravity(centered || showIcon ? Gravity.CENTER : Gravity.START);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            if (showIcon) params.topMargin = dp(8);
            cell.addView(holder.label, params);
        }
        cell.setTag(holder);
        return cell;
    }

    void bind(View cell, AppItem app) {
        Holder holder = (Holder) cell.getTag();
        if (holder.icon != null) repo.loadIcon(app, holder.icon, iconPx, look);
        if (holder.label != null) holder.label.setText(app.name);
        cell.setContentDescription(app.name);
    }
}
