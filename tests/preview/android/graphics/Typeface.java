package android.graphics;
public class Typeface { final String name; final int style; Typeface(String n, int s) { name = n; style = s; }
    public static final Typeface MONOSPACE = new Typeface("DejaVu Sans Mono", 0), SANS_SERIF = new Typeface(System.getProperty("sans", "DejaVu Sans"), 0);
    public static Typeface create(String n, int s) { return new Typeface(System.getProperty(n, "DejaVu Sans"), 0); } }
