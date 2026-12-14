package dev.aetherui.client.media;

import com.mojang.blaze3d.platform.Window;
import dev.aetherui.client.render.UiLayer.Frame;
import net.fabricmc.loader.api.FabricLoader;
import org.lwjgl.sdl.SDLProperties;
import org.lwjgl.sdl.SDLVideo;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicReference;

/** Optional, installed Windows companion. Never installs, downloads or starts a browser on its own. */
public final class MediaHost implements AutoCloseable {
    private static final System.Logger LOG = System.getLogger("AetherMedia");
    private final Path exe = FabricLoader.getInstance().getGameDir().resolve("aether-media/AetherMedia.exe").toAbsolutePath();
    private final AtomicReference<Frame> latest = new AtomicReference<>();
    private volatile boolean closed;
    private volatile String status = "LOADING";
    private volatile Process process;
    private volatile long lastFrame = System.nanoTime();
    private Frame last;

    public String status() { return status; }

    public boolean start(Window game, String id, Frame bounds) {
        if (!System.getProperty("os.name").startsWith("Windows") || !Files.isRegularFile(exe)) {
            status = "MISSING"; return false;
        }
        if (game.isExclusiveFullscreen()) { status = "WINDOW"; return false; }
        if (YouTubeId.parse(id) == null || id.length() != 11) throw new IllegalArgumentException("Video ID");
        long hwnd = SDLProperties.SDL_GetPointerProperty(SDLVideo.SDL_GetWindowProperties(game.handle()),
            SDLVideo.SDL_PROP_WINDOW_WIN32_HWND_POINTER, 0);
        if (hwnd == 0) { status = "WINDOW"; return false; }
        move(bounds);
        Thread.ofVirtual().name("Aether media host").start(() -> run(hwnd, id));
        return true;
    }

    public void move(Frame frame) {
        lastFrame = System.nanoTime();
        if (!frame.equals(last)) { latest.set(frame); last = frame; }
    }

    private void run(long hwnd, String id) {
        try {
            if (closed) return;
            Process child = new ProcessBuilder(exe.toString(), Long.toString(hwnd), id)
                .directory(exe.getParent().toFile()).redirectError(ProcessBuilder.Redirect.DISCARD).start();
            process = child;
            Thread.ofVirtual().name("Aether player status").start(() -> read(child));
            try (var writer = child.outputWriter(StandardCharsets.US_ASCII)) {
                while (!closed && child.isAlive() && System.nanoTime() - lastFrame < 8_000_000_000L) {
                    Frame f = latest.getAndSet(null);
                    if (f != null) {
                        writer.write(f.x() + " " + f.y() + " " + f.w() + " " + f.h() + "\n");
                        writer.flush();
                    }
                    Thread.sleep(15);
                }
                if (child.isAlive()) { writer.write("CLOSE\n"); writer.flush(); }
            }
            if (!child.waitFor(1500, TimeUnit.MILLISECONDS)) child.destroy();
        } catch (IOException | InterruptedException e) {
            if (!closed) LOG.log(System.Logger.Level.WARNING, "Media helper stopped", e);
        } finally {
            var child = process;
            if (child != null && child.isAlive()) child.destroy();
            if (!closed && !status.equals("SIZE") && !status.equals("RUNTIME")) status = "FAILED";
        }
    }

    private void read(Process child) {
        try (var reader = child.inputReader(StandardCharsets.UTF_8)) {
            String line;
            while (!closed && (line = reader.readLine()) != null) {
                if (line.startsWith("RUNTIME")) line = "RUNTIME";
                if (!line.matches("SIZE|READY|PLAYING|PAUSED|ENDED|TIMEOUT|NETWORK|BROWSER|FAILED|RUNTIME|ERROR [0-9]+"))
                    continue;
                LOG.log(System.Logger.Level.INFO, "Player: " + line);
                status = line;
            }
        } catch (IOException ignored) {}
    }

    @Override public void close() {
        closed = true;
        latest.set(null);
    }
}
