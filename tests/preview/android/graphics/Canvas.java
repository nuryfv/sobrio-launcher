package android.graphics;
import java.awt.*; import java.awt.geom.*; import java.util.ArrayDeque;
public class Canvas {
    public final Graphics2D g; private final ArrayDeque<AffineTransform> stack = new ArrayDeque<>();
    public Canvas(Graphics2D g) { this.g = g; }
    public void save() { stack.push(g.getTransform()); } public void restore() { g.setTransform(stack.pop()); }
    public void scale(float x, float y) { g.scale(x, y); } public void translate(float x, float y) { g.translate(x, y); }
    public void rotate(float d) { g.rotate(Math.toRadians(d)); }
    private void paint(Shape s, Paint p) { g.setColor(new Color(p.color, true)); if (p.shader != null) g.setPaint(p.shader.awt);
        if (p.style == Paint.Style.STROKE) { g.setStroke(new BasicStroke(p.width, 1, 1)); g.draw(s); } else g.fill(s); }
    public void drawCircle(float x, float y, float r, Paint p) { paint(new Ellipse2D.Float(x - r, y - r, 2 * r, 2 * r), p); }
    public void drawRoundRect(RectF r, float a, float b, Paint p) { paint(new RoundRectangle2D.Float(r.left, r.top, r.right - r.left, r.bottom - r.top, 2 * a, 2 * b), p); }
    public void drawLine(float a, float b, float c, float d, Paint p) { g.setColor(new Color(p.color, true)); g.setStroke(new BasicStroke(p.width, 1, 1)); g.draw(new Line2D.Float(a, b, c, d)); }
    public void drawPath(Path q, Paint p) { paint(q.p, p); }
    public void drawArc(RectF r, float s, float w, boolean c, Paint p) { paint(new Arc2D.Float(r.left, r.top, r.right - r.left, r.bottom - r.top, -s, -w, Arc2D.OPEN), p); }
    public void drawText(String s, float x, float y, Paint p) { g.setColor(new Color(p.color, true)); g.setFont(p.font());
        for (char ch : s.toCharArray()) { g.drawString(String.valueOf(ch), x, y); x += p.measureText(String.valueOf(ch)); } }
}
