package android.graphics;
import java.awt.Font;
public class Paint {
    public static final int ANTI_ALIAS_FLAG = 1;
    public enum Style { FILL, STROKE } public enum Cap { ROUND } public enum Join { ROUND }
    int color; Style style = Style.FILL; float width = 1, size = 12, spacing; Typeface face = Typeface.SANS_SERIF;
    public Paint(int f) {}
    public void setColor(int c) { color = c; }
    public void setStyle(Style s) { style = s; }
    public void setStrokeCap(Cap c) {} public void setStrokeJoin(Join j) {}
    public void setStrokeWidth(float w) { width = w; }
    public void setTypeface(Typeface f) { face = f; }
    public void setTextSize(float s) { size = s; }
    public void setLetterSpacing(float s) { spacing = s; }
    Shader shader; public Shader setShader(Shader s) { return shader = s; }
    Font font() { return new Font(face.name, face.style, 100).deriveFont(size); }
    static final java.awt.font.FontRenderContext FRC = new java.awt.font.FontRenderContext(null, true, true);
    public float measureText(String s) { return (float) font().getStringBounds(s, FRC).getWidth() + spacing * size * s.length(); }
}
