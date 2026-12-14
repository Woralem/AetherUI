package dev.aetherui.client.render;

import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.util.Objects;
import java.util.function.Consumer;

/** Small vector drawing API. All measurements are in logical units, all colors are ARGB. */
public final class UiCanvas implements AutoCloseable {
    public enum Face {
        MEDIUM("Inter-Medium.ttf"), BOLD("Inter-Bold.ttf");
        private final Font base;
        private final Font[] sizes = new Font[129];
        Face(String name) {
            String path = "/assets/aether-ui/fonts/" + name;
            try (InputStream in = Objects.requireNonNull(UiCanvas.class.getResourceAsStream(path), path)) {
                base = Font.createFont(Font.TRUETYPE_FONT, in);
            } catch (IOException | FontFormatException e) {
                throw new IllegalStateException("Cannot load " + path, e);
            }
        }
        public synchronized Font at(float size) {
            int n = (int) size;
            if (n != size || n <= 0 || n >= sizes.length) return base.deriveFont(size);
            if (sizes[n] == null) sizes[n] = base.deriveFont(size);
            return sizes[n];
        }
    }

    public record Box(float x, float y, float w, float h) {
        public boolean contains(double px, double py) {
            return x <= px && px < x + w && y <= py && py < y + h;
        }
        public float cx() { return x + w * .5f; }
        public float cy() { return y + h * .5f; }
        public Box inset(float amount) {
            return new Box(x + amount, y + amount, w - 2 * amount, h - 2 * amount);
        }
        public Shape shape(float radius) {
            return new RoundRectangle2D.Float(x, y, w, h, radius * 2, radius * 2);
        }
    }

    private final Graphics2D g;

    private UiCanvas(Graphics2D g) { this.g = g; }

    public static UiCanvas begin(BufferedImage target, int designWidth, int designHeight) {
        Graphics2D g = target.createGraphics();
        g.setComposite(AlphaComposite.Clear);
        g.fillRect(0, 0, target.getWidth(), target.getHeight());
        g.setComposite(AlphaComposite.SrcOver);
        g.scale((double) target.getWidth() / designWidth, (double) target.getHeight() / designHeight);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        return new UiCanvas(g);
    }

    public void clip(Shape mask, Consumer<UiCanvas> painter) {
        try (UiCanvas child = new UiCanvas((Graphics2D) g.create())) {
            child.g.clip(mask);
            painter.accept(child);
        }
    }

    /** Translate the origin inside this layer. Useful for drawing a cached part of a larger layout. */
    public void translate(float x, float y) { g.translate(x, y); }

    public void fill(Shape shape, Paint paint) { g.setPaint(paint); g.fill(shape); }
    public void fill(Shape shape, int argb) { fill(shape, color(argb)); }

    public void stroke(Shape shape, float width, int argb) {
        g.setColor(color(argb));
        g.setStroke(new BasicStroke(width, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(shape);
    }

    public void rect(Box bounds, float radius, int argb) { fill(bounds.shape(radius), argb); }

    public void gradient(Box b, float radius, int from, int to) {
        fill(b.shape(radius), new GradientPaint(b.x, b.y, color(from), b.x, b.y + b.h, color(to)));
    }

    public void glow(float x, float y, float radius, int argb) {
        fill(new Ellipse2D.Float(x - radius, y - radius, radius * 2, radius * 2),
            new RadialGradientPaint(x, y, radius, new float[]{0, 1},
                new Color[]{color(argb), color(argb & 0xffffff)}));
    }

    public void dot(float x, float y, float r, int argb) {
        fill(new Ellipse2D.Float(x - r, y - r, 2 * r, 2 * r), argb);
    }

    public void line(float x, float y, float x2, float y2, float weight, int argb) {
        stroke(new Line2D.Float(x, y, x2, y2), weight, argb);
    }

    public static Path2D.Float path(float... points) {
        Path2D.Float result = new Path2D.Float();
        result.moveTo(points[0], points[1]);
        for (int i = 2; i < points.length; i += 2) result.lineTo(points[i], points[i + 1]);
        return result;
    }

    public static Color color(int argb) { return new Color(argb, true); }

    public float measure(String value, Face face, float size) {
        return (float) face.at(size).getStringBounds(value, g.getFontRenderContext()).getWidth();
    }

    /** y is the typographic baseline. */
    public void text(String value, float x, float y, Face face, float size, int argb) {
        g.setFont(face.at(size));
        g.setColor(color(argb));
        g.drawString(value, x, y);
    }

    public void center(String value, float cx, float cy, Face face, float size, int argb) {
        float x = cx - measure(value, face, size) / 2;
        text(value, x, cy + size * .36f, face, size, argb);
    }

    public void image(BufferedImage source, int x, int y, int width, int height) {
        g.drawImage(source, x, y, width, height, null);
    }

    @Override public void close() { g.dispose(); }
}
