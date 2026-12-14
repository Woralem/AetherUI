package dev.aetherui.client.render;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.textures.FilterMode;
import net.minecraft.client.gui.GuiGraphicsExtractor;

import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.nio.ByteOrder;
import java.nio.IntBuffer;
import java.util.function.Consumer;

/** A transparent texture with a caller-owned revision. Only touch it on the client thread. */
public final class UiLayer implements AutoCloseable {
    private final int designWidth, designHeight;
    private BufferedImage image;
    private UiTexture texture;
    private IntBuffer pixels;
    private long painted, uploads, bytes, draws, nanos;
    private boolean valid;

    public UiLayer(int width, int height) {
        if (width < 1 || height < 1) throw new IllegalArgumentException("Layer dimensions must be positive");
        designWidth = width;
        designHeight = height;
    }

    public record Frame(int x, int y, int w, int h) {
        public double localX(double mouseX, int designWidth) { return (mouseX - x) * designWidth / w; }
        public double localY(double mouseY, int designHeight) { return (mouseY - y) * designHeight / h; }
        public Frame map(int localX, int localY, int width, int height, int designWidth, int designHeight) {
            int x0 = Math.round((float) localX * w / designWidth);
            int y0 = Math.round((float) localY * h / designHeight);
            return new Frame(x + x0, y + y0,
                Math.max(1, Math.round((float) (localX + width) * w / designWidth) - x0),
                Math.max(1, Math.round((float) (localY + height) * h / designHeight) - y0));
        }
    }

    public record Stats(long draws, long uploads, long bytes, long paintNanos) {
        public Stats plus(Stats other) {
            return new Stats(draws + other.draws, uploads + other.uploads,
                bytes + other.bytes, paintNanos + other.paintNanos);
        }
    }
    public Stats stats() { return new Stats(draws, uploads, bytes, nanos); }

    public Frame fit(int screenWidth, int screenHeight, int guiScale) {
        double scale = Math.min(1.75 / guiScale, .96 * Math.min((double) screenWidth / designWidth,
                                                                (double) screenHeight / designHeight));
        int w = Math.max(1, (int) Math.round(designWidth * scale));
        int h = Math.max(1, (int) Math.round(designHeight * scale));
        return new Frame((screenWidth - w) / 2, (screenHeight - h) / 2, w, h);
    }

    public void draw(GuiGraphicsExtractor gui, Frame frame, int guiScale, long revision,
                     Consumer<UiCanvas> painter) {
        prepare(Math.max((double) frame.w * guiScale / designWidth,
            (double) frame.h * guiScale / designHeight), revision, painter);
        blit(gui, frame.x, frame.y, frame.w, frame.h);
    }

    /** One texture allocation per density tier, independent of window position or exact display size. */
    public void prepare(double density, long revision, Consumer<UiCanvas> painter) {
        double scale = tier(density);
        int w = (int) Math.ceil(designWidth * scale), h = (int) Math.ceil(designHeight * scale);
        if (matches(w, h, revision)) return;
        long start = System.nanoTime();
        if (image == null || image.getWidth() != w || image.getHeight() != h)
            image = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        try (UiCanvas canvas = UiCanvas.begin(image, designWidth, designHeight)) {
            painter.accept(canvas);
        }
        upload(image, revision, start);
    }

    static double tier(double density) { return density <= 1.1 ? 1 : density <= 1.6 ? 1.5 : 2; }
    boolean ready() { return valid; }
    void discardRaster() { image = null; }
    boolean matches(int width, int height, long revision) {
        return valid && painted == revision && texture.getPixels().getWidth() == width &&
            texture.getPixels().getHeight() == height;
    }

    void upload(BufferedImage raster, long revision, long start) {
        int w = raster.getWidth(), h = raster.getHeight();
        if (texture == null || texture.getPixels().getWidth() != w || texture.getPixels().getHeight() != h) {
            if (texture != null) texture.close();
            valid = false;
            texture = new UiTexture("Aether UI", w, h);
            pixels = texture.getPixels().getPixelBytes().order(ByteOrder.LITTLE_ENDIAN).asIntBuffer();
        }
        image = raster;
        copyRgba(image, pixels);
        texture.upload();
        painted = revision;
        valid = true;
        uploads++;
        bytes += 4L * w * h;
        nanos += System.nanoTime() - start;
    }

    /** Reuse prepared pixels any number of times. Source coordinates are logical, not physical. */
    public void blit(GuiGraphicsExtractor gui, int x, int y, int w, int h) {
        region(gui, x, y, w, h, 0, 0, designWidth, designHeight);
    }

    public void region(GuiGraphicsExtractor gui, int x, int y, int w, int h,
                       int sx, int sy, int sw, int sh) {
        if (!valid) throw new IllegalStateException("Call prepare() before blit()");
        gui.blit(texture.getTextureView(), RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR),
            x, y, x + w, y + h, (float) sx / designWidth, (float) (sx + sw) / designWidth,
            (float) sy / designHeight, (float) (sy + sh) / designHeight);
        draws++;
    }

    /** Source is a full, contiguous TYPE_INT_ARGB image. Target uses little-endian RGBA storage. */
    public static void copyRgba(BufferedImage source, IntBuffer target) {
        int[] data = ((DataBufferInt) source.getRaster().getDataBuffer()).getData();
        for (int i = 0; i < data.length; i++) {
            int argb = data[i];
            target.put(i, (argb & 0xff00ff00) | ((argb >> 16) & 255) | ((argb & 255) << 16));
        }
    }

    @Override public void close() {
        valid = false;
        pixels = null;
        image = null;
        if (texture != null) {
            texture.close();
            texture = null;
        }
    }
}
