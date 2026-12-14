package dev.aetherui.client.render;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;

/** Layers and sprite sheets owned by an OverlayScreen. Define them once in the constructor. */
public final class UiScene implements AutoCloseable {
    private static final ExecutorService RASTER = Executors.newSingleThreadExecutor(
        Thread.ofPlatform().name("Aether raster").daemon().factory());

    public final class Part {
        private final int x, y, w, h;
        private final UiLayer layer;
        private final Consumer<UiCanvas> painter;
        private CompletableFuture<BufferedImage> task;

        private Part(int x, int y, int w, int h, Consumer<UiCanvas> painter) {
            this.x = x; this.y = y; this.w = w; this.h = h;
            layer = new UiLayer(w, h);
            this.painter = canvas -> {
                canvas.translate(-x, -y);
                painter.accept(canvas);
            };
        }

        public void draw(GuiGraphicsExtractor gui, long revision) {
            layer.prepare(density, revision, painter);
            layer.blit(gui, x, y, w, h);
        }

        /**
         * Static, immutable graphics only. Runs the painter off-thread and retains the old texture
         * during scaling. Never capture a live game model, Minecraft objects or mutable controls.
         * Returns false until the first raster is ready.
         */
        public boolean drawStatic(GuiGraphicsExtractor gui) {
            double scale = UiLayer.tier(density);
            int width = (int) Math.ceil(w * scale), height = (int) Math.ceil(h * scale);
            if (task != null && task.isDone()) {
                BufferedImage raster = task.join();
                task = null;
                if (!layer.ready() || (raster.getWidth() == width && raster.getHeight() == height)) {
                    layer.upload(raster, 0, System.nanoTime());
                    layer.discardRaster();
                }
            }
            if (!layer.matches(width, height, 0) && task == null) {
                task = CompletableFuture.supplyAsync(() -> {
                    var raster = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
                    try (UiCanvas c = UiCanvas.begin(raster, w, h)) { painter.accept(c); }
                    return raster;
                }, RASTER);
            }
            if (!layer.ready()) return false;
            layer.blit(gui, x, y, w, h);
            return true;
        }

        private void release() {
            if (task != null) task.cancel(false);
            task = null;
            layer.close();
        }

        public void sprite(GuiGraphicsExtractor gui, int dx, int dy, int dw, int dh,
                           int sx, int sy, int sw, int sh) {
            layer.prepare(density, 0, painter);
            layer.region(gui, dx, dy, dw, dh, sx, sy, sw, sh);
        }
    }

    private final List<Part> parts = new ArrayList<>();
    private double density = 1;

    /** The painter uses scene coordinates and is clipped to the part's bounds. */
    public Part part(int x, int y, int width, int height, Consumer<UiCanvas> painter) {
        Part part = new Part(x, y, width, height, painter);
        parts.add(part);
        return part;
    }

    void density(double value) { density = value; }

    public UiLayer.Stats stats() {
        var total = new UiLayer.Stats(0, 0, 0, 0);
        for (Part part : parts) total = total.plus(part.layer.stats());
        return total;
    }

    @Override public void close() {
        for (Part part : parts) part.release();
    }
}
