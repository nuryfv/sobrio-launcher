package android.graphics;
public class LinearGradient extends Shader { public LinearGradient(float a, float b, float c, float d, int e, int f, TileMode t) {
    awt = new java.awt.GradientPaint(a, b, new java.awt.Color(e, true), c, d, new java.awt.Color(f, true)); } }
