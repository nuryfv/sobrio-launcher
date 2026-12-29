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
    /** Final del degradado y líneas del estilo de cristal; 0 si no se usan. */
    final int backgroundEnd, grid;
    final boolean glass;
    final int popupTheme, dialogTheme;

    private Palette(boolean dark, boolean black, String style, String tint) {
        boolean dots = style.equals("dots");
        glass = style.equals("glass");
        this.dark = dark;
        int plain = black ? 0xFF000000 : dark ? 0xFF121416 : 0xFFF5F5F3;
        // El estilo de puntos va sobre gris medio; la lista de apps y los ajustes usan el fondo liso.
        int[] colors = tint.equals("graphite") ? new int[]{0xFF2A2D31, 0xFF0E1013, 0xFFE6E7E9, 0xFFC6C9CD}
                : tint.equals("forest") ? new int[]{0xFF17352F, 0xFF071713, 0xFFDDEBE4, 0xFFB9D0C5}
                : tint.equals("plum") ? new int[]{0xFF35253F, 0xFF130B1B, 0xFFECE2F1, 0xFFCFBDD8}
                : new int[]{0xFF1B3145, 0xFF081528, 0xFFDCE6EE, 0xFFB9C8D6};
        if (glass) background = black ? 0xFF000000 : colors[dark ? 0 : 2];
        else background = !dots ? plain : black ? 0xFF000000 : dark ? 0xFF55585B : 0xFFC9CBCD;
        backgroundEnd = !glass || black ? background : colors[dark ? 1 : 3];
        grid = dark ? 0x1AFFFFFF : 0x59FFFFFF;
        drawer = !glass || black ? plain : dark ? mix(background, backgroundEnd) : background;
        if (glass) card = dark ? 0x3DDCE8F5 : 0xD91D2B39;
        else card = black ? 0xFF1B1C1E : 0xFF101112;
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
        return new Palette(dark, theme.equals("black"), config.str("home_style"), config.str("glass_tint"));
    }

    private static int mix(int a, int b) {
        return 0xFF000000 | ((a >> 1 & 0x7F7F7F) + (b >> 1 & 0x7F7F7F));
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
