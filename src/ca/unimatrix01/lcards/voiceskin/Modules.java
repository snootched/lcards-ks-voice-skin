// SPDX-License-Identifier: Apache-2.0
package ca.unimatrix01.lcards.voiceskin;

import android.graphics.Canvas;
import android.graphics.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The modules, ported from preview/modules.js: each draws itself in any box of
 * its size class. Kinds: LEVEL (the voice), STATE (the phase), ANSWER, COMMAND
 * and TOOLS (the conversation). Motion rules: listening follows the voice;
 * processing has its own motion (Kiosk Satellite sends level 0 while it thinks);
 * responding follows the answer audio; idle is still. Text modules draw
 * nothing without text, so a frame looks complete with conversation text off.
 */
final class Modules {
    interface Draw {
        void draw(Canvas c, Box b, Turn s, Palette p);
    }

    static final class Module {
        final String key;
        /** The name in the plugin's settings. */
        final String title;
        final Draw draw;

        Module(String key, String title, Draw draw) {
            this.key = key;
            this.title = title;
            this.draw = draw;
        }
    }

    static final String LEVEL = "LEVEL", STATE = "STATE", ANSWER = "ANSWER", COMMAND = "COMMAND", TOOLS = "TOOLS";
    /** kind -> key -> module, in the settings' order. */
    static final Map<String, Map<String, Module>> KINDS = new LinkedHashMap<>();

    private Modules() {}

    private static void add(String kind, String key, String title, Draw draw) {
        Map<String, Module> m = KINDS.get(kind);
        if (m == null) KINDS.put(kind, m = new LinkedHashMap<>());
        m.put(key, new Module(key, title, draw));
    }

    static Module find(String kind, String key) {
        Map<String, Module> m = KINDS.get(kind);
        return m == null || key == null ? null : m.get(key);
    }

    private static float v(Turn s) { return Math.min(1, s.lvl * 1.4f); }

    private static int levelCol(Turn s, Palette p) {
        return "responding".equals(s.state) || "announcement".equals(s.state) ? p.speak : p.listen;
    }

    private static boolean processing(Turn s) { return "processing".equals(s.state); }

    /** A band-shaped module in a tall slot turns a quarter (its start at the bottom) and leaves out its small labels. */
    private static Draw turns(Draw d) {
        return (c, b, s, p) -> {
            if (b.h <= b.w * 1.2f) { d.draw(c, b, s, p); return; }
            c.save();
            c.translate(b.x, b.y + b.h);
            c.rotate(-90);
            d.draw(c, new Box(0, 0, b.h, b.w, true), s, p);
            c.restore();
        };
    }

    private static final String[] PHASES = {"listening", "processing", "responding"};
    private static final String[] GCAT = {"G", "C", "A", "T"};
    private static final String[] IBE = {"I", "B", "E"};
    /** Made on first draw: the stub android.jar the JVM tests load cannot construct one. */
    private static Path lens;
    private static final float[] PEAKS = new float[32];

    static {
        // ======================= LEVEL =======================
        // Mirrored comb ("com wave"): history scrolls left, newest on the right
        add(LEVEL, "comb", "Comb", turns((c, b, s, p) -> {
            float bar = Math.max(2, Math.round(b.w / 160)), gap = bar, mid = b.y + b.h / 2;
            int n = (int) Math.floor(b.w / (bar + gap)), col = levelCol(s, p);
            for (int i = 0; i < n; i++) {
                float val = s.back(n - 1 - i);
                if (processing(s)) val = 0.08f + 0.06f * (float) Math.sin(i * 0.35 - s.t * 6);
                float hh = Math.max(2, val * b.h * 0.95f);
                Kit.rect(c, b.x + i * (bar + gap), mid - hh / 2, bar, hh, col);
            }
            Kit.rect(c, b.x, mid - 0.75f, b.w, 1.5f, Kit.rgba(col, 0.7f));
        }));

        // Spectrum ("crystallization"): dense thin lines, a two-colour gradient, ring nodes on peaks
        add(LEVEL, "spectrum", "Spectrum", turns((c, b, s, p) -> {
            Kit.grid(c, b.x, b.y, b.w, b.h, Math.max(4, Math.round(b.w / 70)), 4, Kit.rgba(p.structure2, 0.35f), 1);
            int n = (int) Math.floor(b.w / 3), every = Math.max(1, n / 6), peaks = 0;
            float mid = b.y + b.h * 0.55f, amp = s.talking() ? 0.15f + v(s) * 0.85f : 0.12f;
            for (int i = 0; i < n; i++) {
                float f = i / (float) n;
                float band = 0.5f + 0.5f * (float) (Math.sin(f * 9 + s.t * 1.3) * Math.sin(f * 3.1 - s.t * 0.7));
                float jitter = Kit.hash(i * 7 + (int) Math.floor(s.t * (processing(s) ? 4 : 12)));
                float scan = processing(s) ? Math.max(0, 1 - Math.abs(f - ((s.t * 0.5f) % 1)) * 8) : 0;
                float shortK = b.h < 120 ? 1.35f : 1;
                float hgt = b.h * 0.9f * Math.min(1, ((band * 0.7f + jitter * 0.3f) * amp + scan * 0.6f) * shortK);
                Kit.alpha = (b.h < 120 ? 0.65f : 0.45f) + 0.35f * jitter;
                Kit.rect(c, b.x + i * 3, mid - hgt * 0.6f, 1.5f, hgt, Kit.lerp(p.data, p.data2, band));
                if (i % every == 3 && peaks < PEAKS.length) { PEAKS[peaks++] = b.x + i * 3; PEAKS[peaks++] = mid - hgt * 0.6f; }
            }
            Kit.alpha = 1;
            for (int k = 0; k < peaks; k += 2) {
                Kit.ring(c, PEAKS[k], PEAKS[k + 1], 5, p.text, 1.5f);
                if (!b.rot) Kit.text(c, pad3(Math.round((PEAKS[k + 1] - b.y) * 3)), PEAKS[k] + 8, PEAKS[k + 1] + 4, 10, p.data2, Kit.LEFT);
            }
        }));

        // Matrix scan: blocks at fixed, centre-weighted places light from the centre out; the core
        // grows brighter as it spreads and the edges go dark first as it contracts
        add(LEVEL, "matrix", "Matrix scan", (c, b, s, p) -> {
            Kit.grid(c, b.x, b.y, b.w, b.h, 6, 6, Kit.rgba(p.structure2, 0.45f), 1);
            float cx = b.x + b.w / 2, cy = b.y + b.h / 2, cell = Math.max(6, Math.round(Math.min(b.w, b.h) / 14));
            float spread = processing(s) ? 0.35f + 0.1f * (float) Math.sin(s.t * 3) : s.talking() ? 0.25f + v(s) * 0.75f : 0.18f;
            int col = levelCol(s, p);
            for (int k = 0; k < 180; k++) {
                float a = Kit.hash(k * 13) * 2 - 1, bb = Kit.hash(k * 29 + 1) * 2 - 1;
                float dx = Math.signum(a) * (float) Math.pow(Math.abs(a), 1.8), dy = Math.signum(bb) * (float) Math.pow(Math.abs(bb), 1.8);
                float r = Math.min(1, (float) Math.hypot(dx, dy));
                if (r > spread) continue;
                float life = Kit.hash(k * 31 + (int) Math.floor(s.t * 3 + Kit.hash(k) * 3));
                float w = cell * (1 + Math.round(Kit.hash(k * 3) * 3)), h = cell * (1 + Math.round(Kit.hash(k * 5) * 2));
                float x = cx + dx * b.w * 0.45f - w / 2, y = cy + dy * b.h * 0.42f - h / 2;
                Kit.alpha = (0.1f + 0.3f * life) * (0.6f + 0.7f * spread) * (1 - 0.6f * (r / spread));
                Kit.rect(c, Math.round(x / cell) * cell, Math.round(y / cell) * cell, w, h, col);
            }
            Kit.alpha = 0.5f;
            Kit.rect(c, cx - cell / 2, b.y + b.h * 0.12f, cell, b.h * 0.76f, col);
            Kit.rect(c, b.x + b.w * 0.1f, cy - cell / 2, b.w * 0.8f, cell, col);
            Kit.alpha = 1;
            float bw = Math.min(b.w * 0.6f, b.h * 1.2f) * (0.8f + 0.2f * spread);
            Kit.brackets(c, cx - bw / 2, b.y + b.h * 0.2f, bw, b.h * 0.6f, p.structure, 12, 3);
            if (processing(s)) Kit.ring(c, cx, cy, cell * 1.2f + (s.t * 20) % cell, p.text, 1.5f);
        });

        // Helix: two strands crossing (a double helix side on); the lens between two crossings carries
        // stripes and a code, letters at the crossings. The wavelength follows the slot's thickness; a
        // tall slot runs it vertically.
        add(LEVEL, "helix", "Helix", (c, b, s, p) -> {
            boolean vertical = b.h > b.w * 1.2f;
            c.save();
            c.clipRect(b.x, b.y, b.x + b.w, b.y + b.h);
            if (vertical) { c.translate(b.x, b.y + b.h); c.rotate(-90); } else c.translate(b.x, b.y);
            float L = vertical ? b.h : b.w, T = vertical ? b.w : b.h;
            float rail = vertical ? 0 : 16, mid = rail + (T - rail) / 2, lam = (T - rail) * 1.7f, half = lam / 2;
            float speed = processing(s) ? lam * 0.9f : lam * 0.22f, off = (s.t * speed) % lam;
            float amp = (T - rail) * 0.4f * (s.talking() ? 0.72f + 0.28f * v(s) : "idle".equals(s.state) ? 0.6f : 0.8f);
            int first = (int) Math.floor(off / half) - 1, n = (int) Math.ceil(L / half) + 3;
            if (rail > 0) Kit.line(c, 0, 6, L, 6, p.structure2, 2);
            for (int k = first; k < first + n; k++) {
                float xa = k * half - off, xb = xa + half;
                int id = k + (int) Math.floor((s.t * speed) / lam) * 2;
                if (xb < 0 || xa > L + half) continue;
                int col = Kit.hash(id * 17 + 3) > 0.62f ? p.data2 : p.data;
                if (lens == null) lens = new Path();
                lens.reset();
                lens.moveTo(xa, mid);
                for (float x = xa; x <= xb; x += 3) lens.lineTo(x, y1(x, mid, amp, off, lam));
                for (float x = xb; x >= xa; x -= 3) lens.lineTo(x, 2 * mid - y1(x, mid, amp, off, lam));
                lens.close();
                c.save();
                c.clipPath(lens);
                for (int r = 0; r < 7; r++) {
                    Kit.alpha = 0.2f + 0.45f * Kit.hash(id * 7 + r);
                    Kit.rect(c, xa + Kit.hash(id * 11 + r) * half, rail, 2 + Kit.hash(r + id * 3) * 7, T - rail, col);
                }
                Kit.alpha = 1;
                c.restore();
                Kit.strokePath(c, lens, col, 2.5f);
                if (half > 64 && !vertical) Kit.text(c, code7(id), (xa + xb) / 2, mid + 6, Math.min(16, half * 0.15f), col, Kit.CENTER, 400, half * 0.8f);
                if (rail > 0) {
                    Kit.rect(c, xa - 0.75f, 6, 1.5f, 6, p.structure2);
                    Kit.text(c, GCAT[(int) Math.floor(Kit.hash(id * 5) * 4) & 3], (xa + xb) / 2, 13, 11, p.structure, Kit.CENTER);
                }
            }
            c.restore();
        });

        // Segmented meter with a letter cap (fine Picard segments)
        add(LEVEL, "meter", "Segmented meter", turns((c, b, s, p) -> {
            int rows = b.h > 70 ? 3 : 1;
            float rh = Math.min(26, (b.h - (rows - 1) * 8) / rows);
            for (int r = 0; r < rows; r++) {
                float y = b.y + r * (rh + 8) + (b.h - rows * rh - (rows - 1) * 8) / 2, capW = rh * 1.1f;
                int n = Math.max(8, (int) Math.floor((b.w - capW) / 9));
                float val = processing(s) ? (r == 1 ? (s.t * 0.7f + r * 0.3f) % 1 : 0)
                    : r == 0 ? v(s) : r == 1 ? Math.min(1, s.avg * 1.4f) : v(s) * (0.6f + 0.4f * (float) Math.sin(s.t * 3));
                float segW = (b.w - capW - n * 2) / n;
                int lit = Math.round(val * n);
                for (int i = 0; i < n; i++) Kit.rect(c, b.x + i * (segW + 2), y, segW, rh, i < lit ? (r == 1 && processing(s) ? p.emphasis : levelCol(s, p)) : p.dark);
                Kit.pill(c, b.x + b.w - capW, y, capW, rh, p.structure2, false, true);
                if (!b.rot) Kit.text(c, IBE[r], b.x + b.w - capW / 2 - 1, y + rh * 0.75f, rh * 0.62f, Kit.BLACK, Kit.CENTER);
            }
        }));

        // Ladder: stacked bars lit from the bottom, brightness falling with each step
        add(LEVEL, "ladder", "Ladder", (c, b, s, p) -> {
            int cols = Math.max(1, (int) Math.floor(b.w / 60)), n = Math.max(6, (int) Math.floor(b.h / 12));
            float gap = 4, bh = (b.h - gap * (n - 1)) / n, cw = (b.w - (cols - 1) * 10) / cols;
            for (int k = 0; k < cols; k++) {
                float val = processing(s) ? 0.5f + 0.5f * (float) Math.sin(s.t * 4 + k) : v(s) * (0.7f + 0.3f * Kit.hash(k + (int) Math.floor(s.t * 10)));
                int lit = Math.round(val * n);
                for (int i = 0; i < n; i++) {
                    boolean on = i < lit;
                    Kit.alpha = on ? 1 - (i / (float) n) * 0.55f : 1;
                    Kit.rect(c, b.x + k * (cw + 10), b.y + b.h - (i + 1) * (bh + gap) + gap, cw, bh, on ? levelCol(s, p) : p.dark);
                }
                Kit.alpha = 1;
            }
        });

        // Classic marker band. Tall enough (28 dp and up): two rows, the top in structure and the
        // bottom in structure2, so a frame's two sweeps can run on into them (tng-4).
        add(LEVEL, "band", "Marker band", turns((c, b, s, p) -> {
            float pos = processing(s) ? (float) Math.sin(s.t * 2) * 0.5f + 0.5f : v(s), avg = Math.min(1, s.avg * 1.4f);
            if (b.h >= 28 && !b.rot) {
                float rh = (b.h - 4) / 2, y2 = b.y + rh + 4;
                bandRow(c, b, b.y, rh, 9, p.structure, p.structure2, 11, p);
                bandRow(c, b, y2, rh, 16, p.structure2, p.structure, 29, p);
                Kit.tri(c, b.x + pos * (b.w - 6) + 3, b.y + rh, rh * 0.75f, p.data, false);
                Kit.tri(c, b.x + avg * (b.w - 6) + 3, y2, rh * 0.75f, p.data2, true);
                return;
            }
            int n = 14;
            float bh = Math.min(22, b.h * 0.35f), y = b.y + b.h / 2 - bh / 2, sw = b.w / n;
            for (int i = 0; i < n; i++) Kit.rect(c, b.x + i * sw, y, sw - 3, bh, i > n - 4 ? p.alert : i % 5 == 3 ? p.structure2 : p.structure);
            Kit.tri(c, b.x + pos * (b.w - 6) + 3, y, 11, p.data, false);
            Kit.tri(c, b.x + avg * (b.w - 6) + 3, y + bh, 11, p.data2, true);
        }));

        // Classic fill block: one tall block filling upward, with a scale
        add(LEVEL, "block", "Fill block", (c, b, s, p) -> {
            float w = Math.min(b.w * 0.4f, 60), x = b.x + (b.w - w) / 2;
            Kit.rect(c, x, b.y, w, b.h, p.dark);
            float val = processing(s) ? 0.5f + 0.5f * (float) Math.sin(s.t * 3) : v(s);
            Kit.rect(c, x, b.y + b.h * (1 - val), w, b.h * val, levelCol(s, p));
            for (int i = 0; i <= 10; i++) Kit.rect(c, x + w + 6, b.y + i * b.h / 10 - 1, i % 5 != 0 ? 8 : 16, 2, p.structure);
            Kit.text(c, Kit.pad2(Math.round(val * 99)), x - 8, b.y + 22, 22, p.structure, Kit.RIGHT, 500, 0);
        });

        // ======================= STATE =======================
        // Word pair: label over value (VOICE ANALYSIS / INCONCLUSIVE)
        add(STATE, "pair", "Word pair", (c, b, s, p) -> {
            Kit.rect(c, b.x, b.y, 6, b.h, "idle".equals(s.state) ? p.dark : p.text);
            float size = Math.min(b.h * 0.42f, 40);
            boolean who = s.nameOnState && !s.speaker.isEmpty(); // a frame without a command place names the speaker here
            Kit.text(c, who ? s.speaker.toUpperCase() : "COMM LINK", b.x + 16, b.y + size * 0.85f, size * 0.7f, who ? s.speakerColour(p) : p.structure, Kit.LEFT, who ? 500 : 400, b.w - 20);
            Kit.text(c, word(s.state), b.x + 16, b.y + size * 0.85f + size * 1.05f, size,
                blinkOn(s) ? ("idle".equals(s.state) ? p.structure2 : p.emphasis) : p.structure2, Kit.LEFT, 400, b.w - 20);
        });
        // Phase blocks: one per phase, the current one lit; side by side in a band, stacked otherwise.
        add(STATE, "blocks", "Phase blocks", (c, b, s, p) -> {
            boolean row = b.w / b.h > 2.5f;
            float gap = 5, bw = row ? (b.w - gap * 2) / 3 : b.w, bh = row ? b.h : (b.h - gap * 2) / 3;
            for (int i = 0; i < 3; i++) {
                String k = PHASES[i];
                float x = b.x + (row ? i * (bw + gap) : 0), y = b.y + (row ? 0 : i * (bh + gap));
                boolean on = k.equals(s.state) || (i == 2 && "announcement".equals(s.state));
                Kit.rect(c, x, y, bw, bh, on ? p.emphasis : p.dark);
                Kit.rect(c, x, y, 5, bh, on ? p.text : p.structure2);
                if (on && processing(s)) {
                    float sx = x + 5 + ((s.t * 0.9f) % 1) * (bw - 30);
                    Kit.alpha = 0.45f;
                    Kit.rect(c, sx, y, 24, bh, p.text);
                    Kit.alpha = 1;
                }
                float size = Math.min(22, Math.min(bh * 0.42f, bw * 0.16f));
                Kit.text(c, Kit.pad2(i + 1), x + 12, y + size * 0.9f + 4, size * 0.6f, on ? Kit.BLACK : p.structure2, Kit.LEFT);
                Kit.text(c, i == 2 && "announcement".equals(s.state) ? "ANNOUNCE" : word(k), x + bw - 8, y + bh - 7, size, on ? Kit.BLACK : p.structure2, Kit.RIGHT, 500, bw - 34);
            }
        });
        // Square + word (header style): the word first; a narrow slot puts a bar over the word
        add(STATE, "header", "Square and word", (c, b, s, p) -> {
            int col = "idle".equals(s.state) ? p.structure2 : processing(s) ? (blinkOn(s) ? p.emphasis : p.structure2) : "listening".equals(s.state) ? p.listen : p.speak;
            String w = word(s.state);
            String who = s.nameOnState && !s.speaker.isEmpty() ? s.speaker.toUpperCase() + " › " : ""; // the speaker, in a frame without a command place
            float per = Kit.measure(who + w, 100, 400) / 100;
            float side = Math.min(b.h * 0.7f, 44), sideSize = Math.min(side, (b.w - side * 0.5f) / per);
            if (b.h > b.w * 0.6f && sideSize < side * 0.75f) {
                float bar = Math.min(10, b.h * 0.15f), size = Math.min(b.h * 0.5f, b.w / per);
                Kit.rect(c, b.x, b.y, b.w, bar, col);
                Kit.text(c, w, b.x, b.y + bar + 6 + size * 0.8f, size, col, Kit.LEFT, 400, Kit.FREE); // sized by measuring the font
                return;
            }
            float q = Math.min(sideSize * 0.72f, b.h * 0.5f), gap = Math.max(6, q * 0.4f), y = b.y + (b.h + sideSize * 0.7f) / 2;
            Kit.rect(c, b.x, y - q, q, q, col);
            float wx = b.x + q + gap;
            if (!who.isEmpty()) {
                Kit.text(c, who, wx, y, sideSize, s.speakerColour(p), Kit.LEFT, 400, b.x + b.w - wx);
                wx += Kit.measure(who, sideSize, 400);
            }
            Kit.text(c, w, wx, y, sideSize, col, Kit.LEFT, 400, b.x + b.w - wx);
        });
        // Pill (classic end cap) holding the word
        add(STATE, "pill", "Pill", (c, b, s, p) -> {
            float h = Math.min(b.h, 60), y = b.y + (b.h - h) / 2;
            Kit.pill(c, b.x, y, b.w, h, "idle".equals(s.state) ? p.structure2 : blinkOn(s) ? p.emphasis : p.structure, true, false);
            String who = s.nameOnState && !s.speaker.isEmpty() ? s.speaker.toUpperCase() + " › " : "";
            Kit.text(c, who + word(s.state), b.x + b.w - 10, y + h - 10, Math.min(24, h * 0.42f), Kit.BLACK, Kit.RIGHT, 500, b.w - h / 2 - 14);
        });

        // ======================= ANSWER =======================
        // Fade: newest lines in view, older lines fade toward the top
        add(ANSWER, "fade", "Fade", (c, b, s, p) -> {
            if (s.ans.isEmpty()) return;
            float size = ansSize(b, s), step = size * 1.22f;
            List<String> lines = Kit.wrap(s.ans, b.w, size, 400);
            int fit = Math.max(1, (int) Math.floor(b.h / step)), from = Math.max(0, lines.size() - fit);
            for (int i = 0; from + i < lines.size(); i++) {
                Kit.alpha = lines.size() > fit ? Math.min(1, 0.3f + 0.7f * (i / (float) Math.max(1, fit - 2))) : 1;
                Kit.text(c, lines.get(from + i), b.x, b.y + (i + 1) * step - size * 0.22f, size, p.text, Kit.LEFT, 400, Kit.FREE);
            }
            Kit.alpha = 1;
        });
        // Pages: a page at a time with a counter; follows the newest page while streaming
        add(ANSWER, "pages", "Pages", (c, b, s, p) -> {
            if (s.ans.isEmpty()) return;
            float size = ansSize(b, s), step = size * 1.22f, foot = 22;
            List<String> lines = Kit.wrap(s.ans, b.w, size, 400);
            int fit = Math.max(1, (int) Math.floor((b.h - foot) / step)), pages = Math.max(1, (int) Math.ceil(lines.size() / (float) fit));
            int page = s.streaming ? pages - 1 : (int) Math.floor(s.t / 5) % pages;
            for (int i = 0; i < fit && page * fit + i < lines.size(); i++) Kit.text(c, lines.get(page * fit + i), b.x, b.y + (i + 1) * step - size * 0.22f, size, p.text, Kit.LEFT, 400, Kit.FREE);
            if (pages > 1) {
                float y = b.y + b.h - 6;
                Kit.line(c, b.x, y - 14, b.x + b.w, y - 14, p.structure2, 1.5f);
                for (int i = 0; i < pages; i++) Kit.rect(c, b.x + i * 14, y - 8, 10, 8, i == page ? p.data : p.dark);
                Kit.text(c, Kit.pad2(page + 1) + " / " + Kit.pad2(pages), b.x + b.w, y, 14, p.data, Kit.RIGHT);
            }
        });
        // Ticker: one line for docked bars; the newest words stay in view while streaming, then it scrolls
        add(ANSWER, "ticker", "Ticker", (c, b, s, p) -> {
            if (s.ans.isEmpty()) return;
            float size = Math.min(b.h * 0.6f, 22 * s.sc), w = Kit.measure(s.ans, size, 400), y = b.y + b.h / 2 + size * 0.35f;
            c.save();
            c.clipRect(b.x, b.y, b.x + b.w, b.y + b.h);
            float x = b.x;
            if (w > b.w) x = s.streaming ? b.x + b.w - w : b.x - ((s.t * 70) % (w + b.w * 0.5f)) + b.w * 0.25f;
            Kit.text(c, s.ans, x, y, size, p.text, Kit.LEFT, 400, Kit.FREE);
            if (w > b.w) for (int i = 0; i < 6; i++) { Kit.alpha = 1 - i / 6f; Kit.rect(c, b.x + i * 5, b.y, 5, b.h, Kit.BLACK); }
            Kit.alpha = 1;
            c.restore();
        });

        // ======================= COMMAND =======================
        // Light bar with an accent end tab, the command in black capitals, right-aligned
        add(COMMAND, "bar", "Light bar", (c, b, s, p) -> {
            float h = Math.min(b.h, 48 * s.sc), y = b.y + (b.h - h) / 2;
            boolean has = !s.cmd.isEmpty();
            Kit.rect(c, b.x, y, b.w - 20, h, has ? p.structure : p.dark);
            Kit.rect(c, b.x + b.w - 14, y, 14, h, has ? p.data : p.dark);
            Kit.rect(c, b.x + 8, y + 8, 6, 6, Kit.BLACK);
            if (!has) return;
            float tab = 0;
            if (!s.speaker.isEmpty()) { // who is talking: a tab in their colour at the start of the bar
                float ns = Math.min(h * 0.5f, 22 * s.sc);
                String name = s.speaker.toUpperCase();
                tab = Math.min(Kit.measure(name, ns, 500) + 28, b.w * 0.4f);
                Kit.rect(c, b.x, y, tab, h, s.speakerColour(p));
                Kit.text(c, name, b.x + 12, y + h * 0.5f + ns * 0.36f, ns, Kit.BLACK, Kit.LEFT, 500, tab - 18);
                tab += 6;
            }
            // one line: shrink to fit down to 70%, then keep the end of the command after an ellipsis
            float full = Math.min(h * 0.55f, 26 * s.sc), room = b.w - 50 - tab, size = full;
            String str = s.cmd.toUpperCase();
            float w = Kit.measure(str, size, 400);
            if (w > room) size = Math.max(full * 0.7f, full * room / w);
            str = tail(str, room, size);
            Kit.text(c, str, b.x + b.w - 30, y + h * 0.5f + size * 0.36f, size, Kit.BLACK, Kit.RIGHT);
        });
        // A plain line: small accent capitals after a short tick
        add(COMMAND, "line", "Line", (c, b, s, p) -> {
            if (s.cmd.isEmpty()) return;
            float size = cmdSize(b, s) * 0.8f;
            boolean who = !s.speaker.isEmpty();
            Kit.rect(c, b.x, b.y + size * 0.2f, 8, size * 0.8f, who ? s.speakerColour(p) : p.emphasis);
            float name = 0; // who is talking, before the command in their colour
            if (who) {
                String n = s.speaker.toUpperCase() + " ›";
                name = Kit.measure(n, size, 500) + size * 0.4f;
                Kit.text(c, n, b.x + 18, b.y + size, size, s.speakerColour(p), Kit.LEFT, 500, b.w - 18);
            }
            List<String> lines = Kit.wrap(s.cmd.toUpperCase(), b.w - 22 - name, size, 400);
            int fit = Math.max(1, (int) Math.floor(b.h / (size * 1.2f)));
            for (int i = 0; i < Math.min(fit, lines.size()); i++) Kit.text(c, lines.get(i), b.x + 18 + name, b.y + size * (1 + i * 1.2f), size, p.emphasis, Kit.LEFT, 400, Kit.FREE);
        });
        // A label over the command, as in the word-pair state
        add(COMMAND, "pair", "Label and command", (c, b, s, p) -> {
            if (s.cmd.isEmpty()) return;
            float size = cmdSize(b, s);
            Kit.rect(c, b.x, b.y, 4, b.h, p.structure2);
            // The label names who is talking, in their colour, when Kiosk Satellite knows
            boolean who = !s.speaker.isEmpty();
            Kit.text(c, who ? s.speaker.toUpperCase() : "COMMAND", b.x + 12, b.y + size * 0.6f, size * 0.55f, who ? s.speakerColour(p) : p.structure2, Kit.LEFT, who ? 500 : 400, b.w - 14);
            List<String> lines = Kit.wrap(s.cmd, b.w - 14, size, 400);
            int fit = Math.max(1, (int) Math.floor((b.h - size * 0.8f) / (size * 1.15f)));
            for (int i = 0; i < Math.min(fit, lines.size()); i++) {
                String l = lines.get(i);
                if (i == fit - 1 && lines.size() > fit) l = l.replaceAll("\\s*\\S+$", "") + " …";
                Kit.text(c, l, b.x + 12, b.y + size * 0.8f + (i + 1) * size * 1.1f, size, p.structure, Kit.LEFT, 400, Kit.FREE);
            }
        });

        // ======================= TOOLS =======================
        // Readout rows: a tick, a code block and the tool line
        add(TOOLS, "rows", "Readout rows", (c, b, s, p) -> {
            float rh = Math.max(18, Math.min(26, b.h / 4)) * Math.min(1.3f, s.sc);
            int fit = Math.max(1, (int) Math.floor(b.h / (rh + 6))), n = s.tools.size(), shown = Math.min(fit, n);
            for (int i = 0; i < shown; i++) {
                String tl = s.tools.get(n - shown + i);
                float y = b.y + i * (rh + 6);
                boolean last = i == shown - 1;
                Kit.rect(c, b.x, y, 4, rh, last && processing(s) ? p.emphasis : p.structure2);
                Kit.rect(c, b.x + 10, y, 46, rh, p.dark);
                Kit.text(c, Kit.pad2(n - shown + i + 1), b.x + 50, y + rh * 0.75f, rh * 0.6f, p.structure, Kit.RIGHT);
                Kit.text(c, tl, b.x + 66, y + rh * 0.76f, rh * 0.68f, last ? p.text : p.structure, Kit.LEFT, 400, b.w - 70);
            }
        });
        // Step counter: PROCESS :: n / n over a rule with a square per tool
        add(TOOLS, "steps", "Step counter", (c, b, s, p) -> {
            int n = s.tools.size();
            float size = Math.min(22, b.h * 0.42f);
            String label = n > 0 ? "PROCESS :: " + n + " / " + n : processing(s) ? "PROCESS :: …" : "PROCESS :: -";
            Kit.text(c, label, b.x + b.w, b.y + size, size, p.data, Kit.RIGHT);
            Kit.line(c, b.x, b.y + size + 8, b.x + b.w, b.y + size + 8, p.data, 2);
            for (int i = 0; i < Math.max(n, 1); i++) Kit.rect(c, b.x + b.w - (i + 1) * 14, b.y + size + 14, 10, 8, i < n ? p.data : p.dark);
            if (n > 0 && b.h > 60) Kit.text(c, s.tools.get(n - 1), b.x + b.w, b.y + size + 44, Math.min(18, size * 0.8f), p.structure, Kit.RIGHT, 400, b.w);
        });
        // Dot row: one dot per tool, filled as they run, the latest tool beside them
        add(TOOLS, "dots", "Dot row", (c, b, s, p) -> {
            int count = s.tools.size(), n = Math.max(count, 3);
            float r = Math.min(5, b.h / 6), y = b.y + Math.min(b.h / 2, 14);
            for (int i = 0; i < n; i++) Kit.dot(c, b.x + r + i * (r * 3), y, r, i < count ? p.data : p.dark);
            if (processing(s)) Kit.dot(c, b.x + r + count * (r * 3), y, r, Math.floor(s.t * 3) % 2 != 0 ? p.emphasis : p.dark);
            if (count > 0) Kit.text(c, s.tools.get(count - 1), b.x + n * r * 3 + 10, y + 6, Math.min(18, b.h * 0.6f), p.structure, Kit.LEFT, 400, b.w - n * r * 3 - 10);
        });
    }


    static String word(String state) {
        switch (state) {
            case "listening": return "LISTENING";
            case "processing": return "PROCESSING";
            case "responding": return "RESPONDING";
            case "announcement": return "ANNOUNCEMENT";
            default: return "STANDBY";
        }
    }

    private static boolean blinkOn(Turn s) {
        return !processing(s) || Math.floor(s.t * 2.2) % 2 == 0;
    }

    private static float ansSize(Box b, Turn s) {
        return Math.max(16, Math.min(34, Math.min(b.h / 4.2f, b.w / 14))) * s.sc;
    }

    private static float cmdSize(Box b, Turn s) {
        return Math.max(14, Math.min(26, b.h * 0.5f)) * s.sc;
    }

    private static float y1(float x, float mid, float amp, float off, float lam) {
        return mid + amp * (float) Math.sin(2 * Math.PI * (x + off) / lam);
    }

    private static void bandRow(Canvas c, Box b, float y, float rh, int n, int main, int other, int seed, Palette p) {
        float x = b.x;
        for (int i = 0; x < b.x + b.w - 4; i++) {
            float sw = Math.min(b.x + b.w - x, b.w / n * (0.7f + Kit.hash(seed + i) * 0.7f));
            Kit.rect(c, x, y, sw - 4, rh, x > b.x + b.w * 0.8f ? p.alert : Kit.hash(seed * 3 + i) > 0.8f ? other : main);
            x += sw;
        }
    }

    private static String pad3(int v) {
        String s = String.valueOf(Math.max(0, v));
        return s.length() >= 3 ? s : "000".substring(s.length()) + s;
    }

    private static String code7(int id) {
        String s = String.valueOf((int) Math.floor(Kit.hash(id * 3) * 9e6));
        return s.length() >= 7 ? s : "0000000".substring(s.length()) + s;
    }

    private static String tailIn = "", tailOut = "";
    private static float tailRoom, tailSize;

    /** The end of str after an ellipsis, whole words, within room (cached: the command rarely changes). */
    private static String tail(String str, float room, float size) {
        if (str.equals(tailIn) && room == tailRoom && size == tailSize) return tailOut;
        String out = str;
        while (Kit.measure(out, size, 400) > room && out.indexOf(' ') >= 0) {
            String rest = out.startsWith("… ") ? out.substring(2) : out;
            int sp = rest.indexOf(' ');
            if (sp < 0) break;
            out = "… " + rest.substring(sp + 1);
        }
        tailIn = str;
        tailRoom = room;
        tailSize = size;
        tailOut = out;
        return out;
    }
}
