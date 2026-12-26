package com.nstut.firstworks;


/** A view of real server work. The client never advances a recipe. */
public final class WorkHud<S> {
    public final S input, output;
    public final String action;
    public final int progress, total, stage, stages;


    public WorkHud(S input, S output, String action, int progress, int total) {
        this(input, output, action, progress, total, 0, 1);
    }

    public WorkHud(S input, S output, String action, int progress, int total, int stage, int stages) {
        this.input = input;
        this.output = output;
        this.action = action;
        this.total = Math.max(1, total);
        this.progress = Math.max(0, Math.min(progress, this.total));
        this.stages = Math.max(1, stages);
        this.stage = Math.max(0, Math.min(stage, this.stages - 1));
    }

    /** Per-player change detection and short completion confirmation. */
    static final class Feed<T> {
        private WorkHud<T> last;
        private long lastTick, doneUntil;

        WorkHud<T> finish(long now) {
            if (last == null) return null;
            doneUntil = now + 8;
            last = new WorkHud<>(last.input, last.output, "done", 1, 1);
            return last;
        }

        WorkHud<T> update(WorkHud<T> next, long now, T empty, java.util.function.BiPredicate<T,T> same) {
            if (now < doneUntil && doneUntil - now <= 8) return null;
            if (next == null) {
                if (last == null) return null;
                last = null;
                return new WorkHud<>(empty, empty, "", 0, 1);
            }
            if (last != null && now >= lastTick && now - lastTick < 12 && last.action.equals(next.action)
                    && last.stage == next.stage && last.stages == next.stages && last.progress == next.progress
                    && last.total == next.total && same.test(last.input, next.input) && same.test(last.output, next.output))
                return null;
            lastTick = now;
            last = next;
            return next;
        }
    }

    public interface Canvas<T> {
        void fill(int left, int top, int right, int bottom, int argb);
        void icon(T stack, int x, int y);
        void text(String text, int x, int y, int argb);
        int width(String text);
        String translate(String key);
    }

    public boolean continuous() { return action.equals("grind") || action.equals("spin"); }
    public boolean ready() { return action.equals("collect") || action.equals("done"); }

    public boolean heatWarning() { return action.equals("hot") || action.equals("tongs_full"); }

    // A pickup rejection is transient and must not replace the server's last work snapshot.
    static final class Inbox<T> {
        private WorkHud<T> work, warning;
        private long updated, warned;

        synchronized void receive(WorkHud<T> view, long now) {
            if (view.heatWarning()) {
                warning = view;
                warned = now;
            } else {
                work = view;
                updated = now;
            }
        }

        synchronized WorkHud<T> current(long now) {
            if (warning != null && now - warned < 2_000_000_000L) return warning;
            warning = null;
            return now - updated < 1_200_000_000L ? work : null;
        }

        synchronized void dismiss() { warning = null; }
    }

    private void drawHeat(Canvas<S> c, int width, int bottom) {
        String title = c.translate(action.equals("tongs_full") ? "hud.firstworks.full" : "hud.firstworks.hot");
        String help = c.translate(action.equals("tongs_full") ? "hud.firstworks.unload" : "hud.firstworks.tongs");
        int limit = width - 42;
        title = fit(c, title, limit);
        help = fit(c, help, limit);
        int size = Math.max(114, Math.max(c.width(title), c.width(help)) + 34);
        int left = (width - size) / 2;
        c.fill(left, bottom - 40, left + size, bottom, 0xd0101015);
        c.fill(left, bottom - 40, left + 2, bottom, 0xffff803c);
        c.icon(input, left + 6, bottom - 37);
        c.icon(output, left + 6, bottom - 19);
        c.text(title, left + 27, bottom - 33, 0xffffa050);
        c.text(help, left + 27, bottom - 15, 0xffffffff);
    }

    private static String fit(Canvas<?> c, String text, int width) {
        if (c.width(text) <= width) return text;
        int end = text.length();
        while (end > 0 && c.width(text.substring(0, end) + "...") > width)
            end = text.offsetByCodePoints(end, -1);
        return text.substring(0, end) + "...";
    }

    /** Positions use GUI units. Keep clear of the vanilla action bar and hotbar. */
    public void draw(Canvas<S> c, int screenWidth, int screenHeight, String useKey, boolean mouse, boolean pressed) {
        if (screenWidth < 144 || screenHeight < 130 || action.isEmpty()) return;
        if (heatWarning()) {
            drawHeat(c, screenWidth, screenHeight - 68);
            return;
        }
        int x = screenWidth / 2, y = screenHeight - 100;
        boolean done = action.equals("done");
        String verb = c.translate("hud.firstworks." + action);
        String key = done || mouse ? "" : " [" + useKey + "]";
        String step = stages > 1 && !done ? "  " + (stage + 1) + "/" + stages : "";
        String label = verb + key + step;
        int half = Math.max(62, Math.min(screenWidth / 2 - 3, (c.width(label) + 25) / 2));
        int accent = ready() ? 0xffa8ec70 : 0xffffcd68;
        c.fill(x-half, y-4, x+half, y+32, 0xaa101015);
        c.fill(x-half+1, y-3, x+half-1, y+31, 0x55000000);
        c.icon(input, x-57, y);
        c.icon(output, x+41, y);
        int left = x-34, top = y+5;
        int cells = !continuous() && !ready() && total <= 12 ? total : 1;
        for (int i = 0; i < cells; i++) {
            int a = left + i*62/cells, b = left + (i+1)*62/cells - (cells == 1 ? 0 : 1);
            c.fill(a, top, b, top+6, 0xff101010);
            c.fill(a+1, top+1, b-1, top+5, 0xff56565b);
            int filled = cells == 1 ? (int)((long)(b-a-2)*progress/total) : i < progress ? b-a-2 : 0;
            if (filled > 0) {
                c.fill(a+1, top+1, a+1+filled, top+5, accent);
                c.fill(a+1, top+1, a+1+filled, top+2, 0x66ffffff);
            }
        }
        for (int i=0; i<5; i++) c.fill(x+30+i, y+3+i, x+31+i, y+12-i, ready() ? accent : 0xffdddddd);
        int tx = x - (c.width(label) + (mouse && !done ? 12 : 0))/2;
        if (mouse && !done) {
            int my = y+18;
            c.fill(tx+1,my,tx+8,my+11,0xffdadada);
            c.fill(tx,my+1,tx+9,my+10,0xffdadada);
            c.fill(tx+1,my+1,tx+8,my+10,0xff303038);
            c.fill(tx+1,my+1,tx+4,my+5,0xff82828a);
            c.fill(tx+5,my+1,tx+8,my+5,pressed ? 0xffffffff : accent);
            tx += 12;
        }
        c.text(label, tx, y+20, ready() ? accent : 0xffffffff);
    }
}
