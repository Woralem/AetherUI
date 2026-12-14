package dev.aetherui.client.media;

import dev.aetherui.client.render.FrameStream;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.concurrent.locks.LockSupport;

/** Offline, 30 Hz RGBA producer. No Java2D, decoder or network access on the render thread. */
public final class RibbonDemo implements AutoCloseable {
    private static final int WIDTH = 640, HEIGHT = 360;
    public final FrameStream frames = new FrameStream(WIDTH, HEIGHT);
    private final Thread worker = Thread.ofPlatform().daemon().name("Aether demo frames").start(this::animate);

    private void animate() {
        ByteBuffer buffer = ByteBuffer.allocateDirect(WIDTH * HEIGHT * 4).order(ByteOrder.LITTLE_ENDIAN);
        int[] pixels = new int[WIDTH * HEIGHT];
        var ints = buffer.asIntBuffer();
        long start = System.nanoTime();
        while (!Thread.currentThread().isInterrupted()) {
            long now = System.nanoTime();
            render(pixels, (now - start) / 1e9);
            ints.put(0, pixels);
            if (!frames.offer(buffer)) return;
            LockSupport.parkNanos(Math.max(0, 33_333_333L - (System.nanoTime() - now)));
        }
    }

    static void render(int[] pixels, double time) {
        for (int y = 0; y < HEIGHT; y++) {
            int shade = 18 + (int) (9 * Math.cos(y / 84.0));
            java.util.Arrays.fill(pixels, y * WIDTH, (y + 1) * WIDTH, 0xff180908 + (shade << 16));
        }
        for (int k = 0; k < 3; k++) {
            for (int x = 0; x < WIDTH; x++) {
                double p = x / 113.0 + k * 1.27 + time * .74;
                double baseline = 193 + 64 * Math.sin(p) + 38 * Math.cos(x / 68.0 - time * 1.2 + k);
                double twist = 57 * Math.cos(p * 1.2 + k - time * .4);
                for (int i = 0; i <= 80; ++i) {
                    int y = (int)(baseline + twist * (i - 40) / 46);
                    int pos = Math.clamp(y, 1, HEIGHT - 2) * WIDTH + x;
                    int a = 14 + (80 - i) / 5;
                    int red = k == 0 ? a : k == 1 ? 2 : a / 2;
                    int green = k == 0 ? 4 : k == 1 ? a : 5;
                    int blue = k == 0 ? a - 5 : k == 1 ? a : a + 12;
                    int old = pixels[pos];
                    pixels[pos] = 0xff000000 | Math.min(255, (old & 255) + red)
                        | Math.min(255, ((old >> 8) & 255) + green) << 8
                        | Math.min(255, ((old >> 16) & 255) + blue) << 16;
                }
            }
        }
    }

    @Override public void close() {
        worker.interrupt();
        frames.close();
    }
}
