package dev.aetherui.client.render;

import dev.aetherui.client.media.YouTubeId;
import java.nio.ByteBuffer;
import java.util.Random;
import java.util.concurrent.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class EngineTest {
    @Test void moveResizeClampAndRestore() {
        UiWindow w = new UiWindow(784, 754);
        var initial = w.layout(590, 410, 2);
        assertSame(initial, w.layout(590, 410, 2));
        w.begin(UiWindow.Gesture.RESIZE, 300, 300);
        w.drag(225, 210);
        w.end();
        var resized = w.layout(590, 410, 2);
        assertTrue(resized.w() < initial.w());
        w.begin(UiWindow.Gesture.MOVE, 10, 10);
        w.drag(-1000, 1000);
        w.end();
        var moved = w.layout(590, 410, 2);
        assertEquals(0, moved.x());
        assertEquals(410, moved.y() + moved.h());
        assertEquals(resized.w(), moved.w());
        assertEquals(392, moved.localX(moved.x() + moved.w() * .5, 784), .001);
        w.reset();
        assertEquals(initial, w.layout(590, 410, 2));
        var random = new Random(28);
        for (int i = 0; i < 5000; i++) {
            int width = 1 + random.nextInt(3000), height = 1 + random.nextInt(2000), scale = random.nextInt(5)+1;
            w.layout(width, height, scale);
            w.begin(i % 2 == 0 ? UiWindow.Gesture.MOVE : UiWindow.Gesture.RESIZE, 0, 0);
            w.drag(random.nextInt(8000)-4000, random.nextInt(8000)-4000);
            w.end();
            var f = w.layout(width, height, scale);
            assertTrue(f.x() >= 0 && f.y() >= 0 && f.w() > 0 && f.h() > 0);
            assertTrue(f.x()+f.w() <= width && f.y()+f.h() <= height);
        }
    }

    @Test void streamKeepsLatestAndCopiesImmediately() {
        var stream = new FrameStream(2, 1);
        var buf = ByteBuffer.allocate(12).position(4);
        for (int i = 0; i < 100; i++) {
            buf.putLong(4, i);
            assertTrue(stream.offer(buf));
        }
        assertEquals(4, buf.position());
        buf.putLong(4, -1);
        var target = ByteBuffer.allocate(8);
        assertTrue(stream.poll(target));
        assertEquals(99, target.getLong(0));
        assertFalse(stream.poll(target));
        assertEquals(99, stream.replaced());
        assertThrows(IllegalArgumentException.class, () -> stream.offer(ByteBuffer.allocate(3)));
        stream.close();
        stream.close();
        assertFalse(stream.offer(buf));
    }

    @Test void producerAndConsumerNeverTearFrames() throws Exception {
        try (FrameStream stream = new FrameStream(8, 1)) {
            var producer = CompletableFuture.runAsync(() -> {
                var data = ByteBuffer.allocate(32);
                for (int i = 1; i <= 30000; i++) {
                    for (int pos = 0; pos < 32; pos += 4) data.putInt(pos, i);
                    assertTrue(stream.offer(data));
                }
            });
            var dest = ByteBuffer.allocate(32);
            int previous = 0;
            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
            while (previous < 30000 && System.nanoTime() < deadline) {
                if (!stream.poll(dest)) { Thread.yield(); continue; }
                int now = dest.getInt(0);
                assertTrue(now > previous);
                for (int j = 4; j < 32; j += 4) assertEquals(now, dest.getInt(j));
                previous = now;
            }
            producer.get(2, TimeUnit.SECONDS);
            assertEquals(30000, previous);
            assertEquals(stream.submitted(), stream.presented() + stream.replaced());
        }
    }

    @Test void acceptsOnlyVideoIdentifiers() {
        String id = "M7lc1UVf-VE";
        for (String link : new String[]{id, "youtu.be/" + id + "?t=8", "https://www.youtube.com/watch?v=" + id,
            "https://youtube.com/shorts/" + id, "https://m.youtube.com/watch?time=12&v=" + id + "&x=b"})
            assertEquals(id, YouTubeId.parse(link));
        for (String link : new String[]{"", "not a url", "https://youtube.com.example/watch?v=" + id,
            "file:///video.mp4", "https://other@youtu.be/" + id, "youtu.be/" + id + "/other",
            "https://example.com/watch?v=" + id, "https://youtu.be:400/" + id, "https://youtu.be/" + id + "a"})
            assertNull(YouTubeId.parse(link));
    }

    @Test void buttonsHaveIndependentAppearance() {
        var controls = new UiControls();
        var left = controls.button(new UiCanvas.Box(0, 0, 50, 24), () -> {});
        var right = controls.button(new UiCanvas.Box(50, 0, 50, 24), () -> {});
        controls.press(55, 18);
        assertEquals(0, controls.state(left));
        assertEquals(5, controls.state(right));
        controls.release(20, 8);
        assertEquals(0, controls.state(right));
        assertEquals(1, controls.state(left));
        controls.theme(UiTheme.OCEAN);
        assertEquals(1, controls.styleVersion());
    }
}
