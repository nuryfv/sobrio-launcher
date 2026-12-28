package app.sobrio.launcher;

import android.content.Context;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.view.View;
import android.view.Window;

/** Colores del tema elegido. */
final class Palette {
    final boolean dark;
    final int background, drawer, text, muted, line, ripple, card, accent;
    final int popupTheme, dialogTheme;

    private Palette(boolean dark, boolean black, boolean dots) {
        this.dark = dark;
        int plain = black ? 0xFF000000 : dark ? 0xFF121416 : 0xFFF5F5F3;
        // El estilo de puntos va sobre gris medio; la lista de apps y los ajustes usan el fondo liso.
        background = !dots ? plain : black ? 0xFF000000 : dark ? 0xFF55585B : 0xFFC9CBCD;
        drawer = plain;
        card = black ? 0xFF1B1C1E : 0xFF101112;
        accent = 0xFFF0321E;
        text = dark ? 0xFFECEEF0 : 0xFF17191B;
        muted = dark ? 0xFFA3A9AF : 0xFF5C6166;
        line = dark ? 0x26FFFFFF : 0x1F000000;
        ripple = dark ? 0x33FFFFFF : 0x24000000;
        popupTheme = dark ? android.R.style.Theme_Material : android.R.style.Theme_Material_Light;
        dialogTheme = dark ? android.R.style.Theme_Material_Dialog_Alert
                : android.R.style.Theme_Material_Light_Dialog_Alert;
    }

    static Palette of(Context context, Config config) {
        String theme = config.str("theme");
        boolean dark = !theme.equals("light");
        if (theme.equals("system")) {
            int night = context.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
            dark = night != Configuration.UI_MODE_NIGHT_NO;
        }
        return new Palette(dark, theme.equals("black"), config.is("home_style", "dots"));
    }

    int backgroundWithAlpha(int percent) {
        return (background & 0xFFFFFF) | ((255 * percent / 100) << 24);
    }

    /** Respuesta visual al tocar o enfocar con teclado. */
    Drawable touch(int radiusPx) {
        GradientDrawable mask = new GradientDrawable();
        mask.setColor(0xFFFFFFFF);
        mask.setCornerRadius(radiusPx);
        return new RippleDrawable(ColorStateList.valueOf(ripple), null, mask);
    }

    /** Barras transparentes con iconos legibles sobre este tema. */
    void applyBars(Window window, boolean fullscreen) {
        window.setStatusBarColor(0);
        window.setNavigationBarColor(0);
        int flags = View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION;
        if (fullscreen) flags |= View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY;
        else flags |= View.SYSTEM_UI_FLAG_LAYOUT_STABLE;
        if (!dark) flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | 0x10; // 0x10 = LIGHT_NAVIGATION_BAR (API 26)
        window.getDecorView().setSystemUiVisibility(flags);
    }
}
