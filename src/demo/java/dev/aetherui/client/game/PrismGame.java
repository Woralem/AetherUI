package dev.aetherui.client.game;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

/** Pure simulation. Coordinates start in the top left. Zero means an empty cell. */
public final class PrismGame {
    public static final int COLS = 8, ROWS = 12, TARGET = 24;
    public enum Phase { READY, PLAYING, PAUSED, OVER }
    public record Tile(int x, int y, int color) {}
    // A rotating elbow with one pivot. The other two cells are adjacent spokes.
    private static final int[] DX = {1, 0, -1, 0}, DY = {0, 1, 0, -1};
    private final int[][] grid = new int[ROWS][COLS];
    private final Random random;
    private final List<Tile> flashes = new ArrayList<>();
    private int[] piece, next;
    private int x, y, direction, ticks, score, best, cleared, chain, flashTicks;
    private long revision;
    private Phase phase;

    public PrismGame() { this(new Random()); }
    public PrismGame(Random random) {
        this.random = random;
        reset();
    }

    public void reset() {
        for (int[] row : grid) Arrays.fill(row, 0);
        // A solvable opening. A first vertical drop joins the mint group.
        grid[8]  = new int[]{0,0,0,0,0,0,0,2};
        grid[9]  = new int[]{3,0,0,0,0,4,0,2};
        grid[10] = new int[]{3,1,2,0,4,4,1,3};
        grid[11] = new int[]{1,1,2,2,3,2,1,1};
        score = cleared = chain = flashTicks = 0;
        flashes.clear();
        phase = Phase.READY;
        next = new int[]{1, 4, 3};
        spawn();
        next = new int[]{2, 3, 1};
    }

    public Phase phase() { return phase; }
    public int score() { return score; }
    public int best() { return best; }
    public int level() { return 1 + cleared / TARGET; }
    public int progress() { return cleared % TARGET; }
    public int chain() { return chain; }
    public int cell(int col, int row) { return grid[row][col]; }
    public int next(int i) { return next[i]; }
    public long revision() { return revision; }
    public List<Tile> flashes() { return List.copyOf(flashes); }
    public int flashTicks() { return flashTicks; }

    public void toggle() {
        phase = switch (phase) {
            case PLAYING -> Phase.PAUSED;
            case READY, PAUSED -> Phase.PLAYING;
            case OVER -> { reset(); yield Phase.PLAYING; }
        };
        revision++;
    }

    public void pause() {
        if (phase == Phase.PLAYING) toggle();
    }

    public void tick() {
        if (phase != Phase.PLAYING) return;
        if (flashTicks > 0) {
            if (--flashTicks == 0) flashes.clear();
            revision++;
        }
        if (++ticks >= Math.max(4, 19 - 2 * (level() - 1))) down();
    }

    private boolean active() {
        if (phase == Phase.READY) toggle();
        return phase == Phase.PLAYING;
    }

    public void slide(int step) {
        if (active() && Math.abs(step) == 1 && fits(x + step, y, direction)) {
            x += step;
            revision++;
        }
    }

    public void rotate() {
        if (!active()) return;
        int d = (direction + 1) % 4;
        // Shift off the side, ceiling or floor when there is room.
        for (int[] offset : new int[][]{{0,0},{-1,0},{1,0},{0,-1},{0,1}}) {
            if (fits(x + offset[0], y + offset[1], d)) {
                x += offset[0];
                y += offset[1];
                direction = d;
                revision++;
                return;
            }
        }
    }

    public void down() {
        if (!active()) return;
        ticks = 0;
        if (fits(x, y + 1, direction)) {
            y++;
            revision++;
        } else lock();
    }

    public void drop() {
        if (!active()) return;
        y = landingRow();
        lock();
    }

    private int landingRow() {
        int row = y;
        while (fits(x, row + 1, direction)) row++;
        return row;
    }

    public Tile tile(int i, boolean ghost) {
        int row = ghost ? landingRow() : y;
        if (i == 0) return new Tile(x, row, piece[0]);
        int d = (direction + i - 1) % 4;
        return new Tile(x + DX[d], row + DY[d], piece[i]);
    }

    private boolean fits(int px, int py, int dir) {
        int d2 = (dir + 1) % 4;
        return free(px, py) && free(px + DX[dir], py + DY[dir]) && free(px + DX[d2], py + DY[d2]);
    }

    private boolean free(int col, int row) {
        return col >= 0 && col < COLS && row >= 0 && row < ROWS && grid[row][col] == 0;
    }

    private void spawn() {
        x = COLS / 2 - 1;
        y = ticks = 0;
        direction = 0;
        piece = next;
        next = new int[]{1 + random.nextInt(4), 1 + random.nextInt(4), 1 + random.nextInt(4)};
        if (!fits(x, y, direction)) phase = Phase.OVER;
        revision++;
    }

    private void lock() {
        for (int i = 0; i < 3; i++) {
            Tile t = tile(i, false);
            grid[t.y][t.x] = t.color;
        }
        chain = 0;
        flashes.clear();
        settle();
        int count;
        while ((count = clearGroups()) > 0) {
            score += count * 25 * ++chain * level();
            cleared += count;
            settle();
        }
        flashTicks = chain > 0 ? 6 : 0;
        best = Math.max(best, score);
        spawn();
    }

    private void settle() {
        for (int col = 0; col < COLS; col++) {
            int write = ROWS;
            for (int row = ROWS - 1; row >= 0; row--) {
                if (grid[row][col] != 0) grid[--write][col] = grid[row][col];
            }
            while (write > 0) grid[--write][col] = 0;
        }
    }

    // Mark all groups before applying gravity, so simultaneous clears score as one wave.
    private int clearGroups() {
        int start = flashes.size();
        boolean[][] visited = new boolean[ROWS][COLS];
        List<Tile> group = new ArrayList<>();
        for (int row = 0; row < ROWS; row++) {
            for (int col = 0; col < COLS; col++) {
                int color = grid[row][col];
                if (color == 0 || visited[row][col]) continue;
                group.clear();
                visit(col, row, color, visited, group);
                if (group.size() >= 4) flashes.addAll(group);
            }
        }
        for (int i = start; i < flashes.size(); i++) {
            Tile t = flashes.get(i);
            grid[t.y][t.x] = 0;
        }
        return flashes.size() - start;
    }

    private void visit(int col, int row, int color, boolean[][] visited, List<Tile> group) {
        if (col < 0 || col >= COLS || row < 0 || row >= ROWS ||
            visited[row][col] || grid[row][col] != color) return;
        visited[row][col] = true;
        group.add(new Tile(col, row, color));
        for (int i = 0; i < 4; i++) visit(col + DX[i], row + DY[i], color, visited, group);
    }
}
