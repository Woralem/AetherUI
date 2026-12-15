package dev.aetherui.client.render;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.textures.FilterMode;
import net.minecraft.client.gui.GuiGraphicsExtractor;

import java.nio.ByteBuffer;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Single producer, single consumer RGBA8 stream, top row first. offer() may run on a decoder thread.
 * draw() and close() belong to the client thread. Old pending frames are replaced, never queued.
 */
public final class FrameStream implements AutoCloseable {
    private final int width, height, size;
    private final AtomicReference<ByteBuffer> pending = new AtomicReference<>();
    private final ArrayBlockingQueue<ByteBuffer> pool = new ArrayBlockingQueue<>(3);
    private volatile boolean closed;
    private UiTexture texture;
    private volatile long submitted, replaced, presented;

    public FrameStream(int width, int height) {
        if (width < 1 || height < 1 || (long) width * height > 4096L * 2160)
            throw new IllegalArgumentException("Unsupported frame size");
        this.width = width;
        this.height = height;
        size = width * height * 4;
        // At most one being consumed, one pending and one being filled.
        for (int i = 0; i < 3; i++) pool.add(ByteBuffer.allocateDirect(size));
    }

    /** Copies one frame. Source position is unchanged, and the producer may reuse it immediately. */
    public boolean offer(ByteBuffer rgba) {
        if (closed) return false;
        if (rgba.remaining() != size) throw new IllegalArgumentException("Expected " + size + " RGBA bytes");
        ByteBuffer writing = pool.poll();
        if (writing == null) return false;
        writing.put(0, rgba, rgba.position(), size);
        ByteBuffer old = pending.getAndSet(writing);
        if (old != null) {
            replaced++;
            pool.offer(old);
        }
        submitted++;
        if (closed) { pending.set(null); return false; }
        return true;
    }

    /** Testable CPU hand-off. Use this or draw(), never both on different threads. */
    boolean poll(ByteBuffer target) {
        ByteBuffer frame = pending.getAndSet(null);
        if (frame == null) return false;
        target.put(0, frame, 0, size);
        pool.offer(frame);
        presented++;
        return true;
    }

    public boolean draw(GuiGraphicsExtractor gui, int x, int y, int w, int h) {
        if (closed || (texture == null && pending.get() == null)) return false;
        if (texture == null) texture = new UiTexture("Aether video", width, height);
        if (pending.get() != null && poll(texture.getPixels().getPixelBytes())) texture.upload();
        gui.blit(texture.getTextureView(), RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR),
            x, y, x + w, y + h, 0, 1, 0, 1);
        return true;
    }

    public int width(){return width;}
    public int height(){return height;}
    public long submitted() { return submitted; }
    public long replaced() { return replaced; }
    public long presented() { return presented; }

    @Override public void close() {
        closed = true;
        pending.set(null);
        pool.clear();
        if (texture != null) { texture.close(); texture = null; }
    }
}
