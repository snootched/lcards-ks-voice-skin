// SPDX-License-Identifier: Apache-2.0
package ca.unimatrix01.lcards.voiceskin;

import android.graphics.Canvas;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The frames, ported from preview/frames.js: the structure (sweeps, elbows,
 * bars, title) and the named slots the modules plug into. Rules: the answer
 * gets the biggest slot; optional slots drop out on small screens; portrait is
 * a rule of the same frame. A frame object belongs to one view: layout() keeps
 * its geometry for draw(). Docked frames lay out in their own box (the
 * overlay is the bar), at most MAX_DOCKED wide and {@link Frame#dockedHeight} tall.
 */
final class Frames {
    static final float MAX_DOCKED = 760;

    static final class Slot {
        final Box box;
        final String kind;
        final String def;
        final boolean optional;

        Slot(float x, float y, float w, float h, String kind, String def, boolean optional) {
            this.box = new Box(x, y, w, h);
            this.kind = kind;
            this.def = def;
            this.optional = optional;
        }
    }

    /** What the user sets that the frame draws: the title and the number decoration. */
    static final class Options {
        final String title;
        final boolean decor;

        Options(String title, boolean decor) {
            this.title = title;
            this.decor = decor;
        }
    }

    abstract static class Frame {
        final String key, name;
        final boolean docked;
        /** The slot the "level" setting fills; others are named by their own key. */
        final String mainLevel;
        final Map<String, Slot> slots = new LinkedHashMap<>();

        Frame(String key, String name, boolean docked, String mainLevel) {
            this.key = key;
            this.name = name;
            this.docked = docked;
            this.mainLevel = mainLevel;
        }

        float dockedHeight() { return 0; }

        abstract void layout(float w, float h);

        abstract void draw(Canvas c, float w, float h, Turn s, Palette p, Options o);

        void slot(String name, float x, float y, float w, float h, String kind, String def) {
            slots.put(name, new Slot(x, y, w, h, kind, def, false));
        }

        void optional(String name, float x, float y, float w, float h, String kind, String def) {
            slots.put(name, new Slot(x, y, w, h, kind, def, true));
        }
    }

    /** The frame keys in the settings' order, full then docked. */
    static final String[] FULL = {"deck", "bracket", "scan", "frame"};
    static final String[] DOCKED = {"header", "bracketbar", "pillbar", "strip"};
    static final Map<String, String> NAMES = new LinkedHashMap<>();

    static {
        for (String k : FULL) NAMES.put(k, create(k).name);
        for (String k : DOCKED) NAMES.put(k, create(k).name);
    }

    private Frames() {}

    static Frame create(String key) {
        switch (key) {
            case "deck": return new Deck();
            case "bracket": return new Bracket();
            case "scan": return new Scan();
            case "frame": return new ClassicFrame();
            case "header": return new Header();
            case "bracketbar": return new BracketBar();
            case "pillbar": return new PillBar();
            case "strip": return new Strip();
            default: return null;
        }
    }

    static boolean small(float w, float h) { return Math.min(w, h) < 520; }

    static void dim(Canvas c, float w, float h, Turn s) {
        Kit.rect(c, 0, 0, w, h, Kit.rgba(Kit.BLACK, s.bg));
    }

    private static final int[] CASCADE = new int[3];

    /** The frame's one decorative number cascade, on black; processing runs it twice as fast. */
    static void decor(Canvas c, float x, float y, float w, float h, Turn s, Palette p, float size) {
        CASCADE[0] = p.data;
        CASCADE[1] = p.dark;
        CASCADE[2] = p.text;
        Kit.cascade(c, x, y, w, h, s.t, CASCADE, size, "processing".equals(s.state) ? 2 : 1);
    }

    // ---------------- FULL, Picard ----------------
    /** Comm-wave deck: two facing sweeps meet at a centre band; the wave above, the conversation below. */
    static final class Deck extends Frame {
        float m, sw, bandY, bandH, x0;

        Deck() { super("deck", "Comm-wave deck", false, "wave"); }

        @Override void layout(float w, float h) {
            slots.clear();
            boolean port = h > w;
            m = 20; sw = port ? 64 : Math.max(90, Math.min(130, w * 0.11f)); bandH = 14;
            bandY = port ? h * 0.3f : h * 0.38f; x0 = m + sw + (port ? 22 : 36);
            float bw = w - x0 - m, top = m + 44, waveH = bandY - top - 22;
            float by = bandY + bandH + 40, ansTop = by + (port ? 132 : 76), foot = h - m - 6;
            boolean withTools = !port && !small(w, h) && w >= 900;
            slot("wave", x0, top, bw, waveH, Modules.LEVEL, "comb");
            slot("state", x0, by, port ? bw : bw * 0.3f, 60, Modules.STATE, "pair");
            slot("command", port ? x0 : x0 + bw * 0.3f + 18, port ? by + 70 : by + 6, port ? bw : bw * 0.7f - 18, 50, Modules.COMMAND, "line");
            slot("answer", x0, ansTop, withTools ? bw * 0.66f : bw, foot - ansTop - (port ? 70 : 0), Modules.ANSWER, "fade");
            if (withTools) optional("tools", x0 + bw * 0.7f, ansTop, bw * 0.3f, foot - ansTop, Modules.TOOLS, "rows");
            else if (port) optional("tools", x0, foot - 56, bw, 56, Modules.TOOLS, "dots");
        }

        @Override void draw(Canvas c, float w, float h, Turn s, Palette p, Options o) {
            dim(c, w, h, s);
            Kit.elbow(c, m, bandY - 8, sw, bandY - 8 - m, 10, x0 - m + 60, 40, p.structure, "bl", 14);
            Kit.elbow(c, m, bandY + bandH + 8, sw, h - m - bandY - bandH - 8, 10, x0 - m + 60, 40, p.structure2, "tl", 14);
            Kit.rect(c, x0 + 66, bandY - 3, w - m - x0 - 66, 3, p.dark);
            Kit.rect(c, x0 + 66, bandY + bandH, w - m - x0 - 66, 3, p.dark);
            int lit = (int) Math.floor(s.t * 8) % 5;
            for (int gi = 0; gi < 4; gi++) for (int i = 0; i < 5; i++)
                Kit.rect(c, x0 + 80 + gi * ((w - x0) * 0.2f) + i * 7, bandY + 2, 3, bandH - 4, gi == 1 && "processing".equals(s.state) && lit == i ? p.emphasis : p.structure2);
            Kit.text(c, "47-1", m + sw - 8, bandY - 18, 13, Kit.BLACK, Kit.RIGHT, 400, sw - 14);
            Kit.text(c, o.title, w - m, m + 28, 32, p.emphasis, Kit.RIGHT, 400, w - x0);
            Kit.text(c, "VOICE COM WAVE 0018", x0, m + 38, 12, p.structure, Kit.LEFT);
            Kit.line(c, x0, m + 42, w - m, m + 42, p.structure2, 2);
            float iy = bandY + bandH + 52, ih = h - m - 14 - iy;
            if (o.decor && ih > 60) {
                Kit.rect(c, m + 10, iy, sw - 20, ih, Kit.BLACK);
                decor(c, m + 12, iy + 2, sw - 24, ih - 4, s, p, 12);
            }
        }
    }

    /** Briefing bracket: a thick C with a thin inner sweep round the conversation; the spine holds the level. */
    static final class Bracket extends Frame {
        float m, bx, by, bh, sp, cx, cw, arm;

        Bracket() { super("bracket", "Briefing bracket", false, "level"); }

        @Override void layout(float w, float h) {
            slots.clear();
            boolean port = h > w;
            m = 22; float hdr = 64; bx = m + (port ? 4 : 30); by = m + hdr; bh = h - by - m - 8; sp = port ? 84 : 120;
            cx = bx + sp + (port ? 22 : 36); cw = w - cx - m - 10; arm = Math.min(cw * 0.6f, 460);
            float armEnd = cx + 10 + arm * 0.3f, top = port ? by + 100 : by + 40;
            slot("level", bx + 12, by + 64, sp - 24, port ? bh - 128 : Math.max(60, bh - 190), Modules.LEVEL, "ladder");
            if (port) slot("state", cx, by + 40, cw, 48, Modules.STATE, "blocks");
            else slot("state", bx + 10, by + bh - 116, sp - 20, 70, Modules.STATE, "blocks");
            slot("command", cx, top, cw, 52, Modules.COMMAND, "bar");
            slot("answer", cx + 24, top + 70, cw - 24, by + bh - 44 - top - 70, Modules.ANSWER, "fade");
            if (!small(w, h) && w - m - armEnd >= 220) optional("tools", armEnd + 24, by + bh - 40, w - m - armEnd - 24, 40, Modules.TOOLS, "steps");
        }

        @Override void draw(Canvas c, float w, float h, Turn s, Palette p, Options o) {
            dim(c, w, h, s);
            float hh = 35, ts = Kit.capSize(hh, 400), tw = Math.min(Kit.measure(o.title, ts, 400), w * 0.5f), barEnd = w - m - 34 - tw - 16;
            Kit.rect(c, m, m, 60, hh, p.emphasis);
            if (o.decor) { // the header runs on in short coded segments
                float x = m + 68;
                for (int k = 0; x < barEnd - 30; k++) {
                    float segW = Math.min(barEnd - x, 44 + (float) Math.floor(Kit.hash(k * 7 + 1) * 5) * 14);
                    Kit.rect(c, x, m, segW, 26, k % 4 == 2 ? p.structure : p.structure2);
                    if (segW > 40) Kit.text(c, String.valueOf((int) Math.floor(Kit.hash(k * 13 + 2) * 9000) + 1000), x + segW - 5, m + 22, 11, Kit.BLACK, Kit.RIGHT);
                    x += segW + 5;
                }
            } else Kit.rect(c, m + 68, m, barEnd - m - 68, 26, p.emphasis);
            Kit.rect(c, m + 68, m + 32, barEnd - m - 68, 3, p.emphasis);
            Kit.text(c, o.title, w - m - 34, m + hh, ts, p.emphasis, Kit.RIGHT, 400, tw);
            Kit.rect(c, w - m - 24, m, 24, hh, p.emphasis);
            Kit.elbow(c, bx, by, sp, bh / 2, 22, cx - bx + arm * 0.3f, 60, p.structure2, "tl", 40);
            Kit.elbow(c, bx, by + bh, sp, bh / 2, 22, cx - bx + arm * 0.3f, 60, p.structure2, "bl", 40);
            Kit.sweep(c, bx + sp + 10, by + 32, cx - bx - sp + arm * 0.3f, bh / 2 - 32, 30, p.structure, 2, "tl");
            Kit.sweep(c, bx + sp + 10, by + bh - 32, cx - bx - sp + arm * 0.3f, bh / 2 - 32, 30, p.structure, 2, "bl");
            for (String k : new String[] {"level", "state"}) {
                Slot sl = slots.get(k);
                if (sl != null && sl.box.x < cx) Kit.rect(c, sl.box.x - 4, sl.box.y - 4, sl.box.w + 8, sl.box.h + 8, Kit.BLACK);
            }
            Kit.text(c, "R 03 9920", bx + sp - 10, by + 48, 13, Kit.BLACK, Kit.RIGHT, 400, sp - 14);
        }
    }

    // ---------------- FULL, classic ----------------
    /** Scan display (tng-4): a header band of numbers, two sweeps turning into a two-row band, a scope and the conversation. */
    static final class Scan extends Frame {
        float side, top, by, px, pw, py, scopeH, barH;

        Scan() { super("scan", "Scan display", false, "band"); }

        @Override void layout(float w, float h) {
            slots.clear();
            boolean port = h > w, tiny = small(w, h);
            side = port ? 84 : 140; top = tiny ? 110 : port ? 140 : 160; barH = tiny ? 28 : 36;
            by = top + 26; px = side + 24; pw = w - px - 14; scopeH = tiny ? 0 : Math.min(140, h * 0.2f);
            py = by + 64 + (port ? 64 : 0);
            float ansTop = py + scopeH + (scopeH > 0 ? 18 : 0) + 44;
            slot("band", side + 78, by, w - side - 90, 34, Modules.LEVEL, "band");
            if (port) slot("state", px, by + 64, pw, 48, Modules.STATE, "blocks");
            else slot("state", 0, by + 120, side, Math.min(200, h - by - 140), Modules.STATE, "blocks");
            if (scopeH > 0) optional("scope", px, py, pw - 40, scopeH, Modules.LEVEL, "comb");
            slot("command", px, ansTop - 40, pw, 34, Modules.COMMAND, "line");
            slot("answer", px, ansTop, pw, h - ansTop - 14, Modules.ANSWER, "fade");
        }

        @Override void draw(Canvas c, float w, float h, Turn s, Palette p, Options o) {
            dim(c, w, h, s);
            boolean port = h > w;
            float ts = Kit.capSize(barH, 500), tw = Math.min(Kit.measure(o.title, ts, 500), w - side - 80);
            float arm = 15, yA = Math.max(84, top * 0.55f);
            Kit.elbow(c, 0, 0, side, yA, barH, w - 12 - tw - 16, 70, p.structure, "tl", 40);
            Kit.elbow(c, 0, by + arm, side, by + arm - yA - 4, arm, side + 70, 50, p.structure, "bl", 24);
            Kit.text(c, "LCARS 23295", side - 8, Math.min(barH + 46, yA - 8), 15, Kit.BLACK, Kit.RIGHT, 400, side - 12);
            Kit.text(c, "01-23564", side - 8, yA + 22, 15, Kit.BLACK, Kit.RIGHT, 400, side - 12);
            Kit.text(c, o.title, w - 12, barH, ts, p.structure2, Kit.RIGHT, 500, tw);
            if (o.decor) decor(c, side + 24, barH + 14, w - side - 36, top - barH - 26, s, p, 13);
            Kit.elbow(c, 0, by + arm + 4, side, h - by - arm - 4, arm, side + 70, 50, p.structure2, "tl", 24);
            if (port) Kit.text(c, "02-24156", side - 8, h - 14, 15, Kit.BLACK, Kit.RIGHT, 400, side - 12);
            if (scopeH > 0) {
                Kit.grid(c, px, py, pw - 40, scopeH, 10, 1, p.structure2, 2);
                Kit.rect(c, px + pw - 32, py, 10, scopeH, p.text);
                Kit.rect(c, px + pw - 16, py, 10, scopeH, p.text);
            }
        }
    }

    /** Classic frame: two elbows and a side column of phase blocks, the cascade inset in its middle block. */
    static final class ClassicFrame extends Frame {
        float side, bar, split;

        ClassicFrame() { super("frame", "Classic frame", false, "level"); }

        @Override void layout(float w, float h) {
            slots.clear();
            boolean port = h > w;
            side = port ? 116 : 176; bar = 30; split = h * (port ? 0.34f : 0.5f);
            float cx = side + 44, cw = w - cx - 30, lx = w * (port ? 0.3f : 0.36f);
            slot("state", 0, split * 0.32f + 6, side, split - split * 0.32f - 6, Modules.STATE, "blocks");
            slot("level", lx + 6, h - bar, w - lx - 6 - 46, bar, Modules.LEVEL, "meter");
            slot("command", cx, bar + 30, cw, 44, Modules.COMMAND, "line");
            slot("answer", cx, bar + 86, cw, h - bar - 86 - bar - 26, Modules.ANSWER, "fade");
        }

        @Override void draw(Canvas c, float w, float h, Turn s, Palette p, Options o) {
            dim(c, w, h, s);
            boolean port = h > w;
            Kit.elbow(c, 0, 0, side, split * 0.32f, bar, w * 0.62f, 70, p.structure, "tl", -1);
            Kit.rect(c, w * 0.62f + 6, 0, w - w * 0.62f - 6 - 46, bar, p.structure2);
            Kit.pill(c, w - 40, 0, 40, bar, p.emphasis, false, true);
            Kit.text(c, o.title, w - 52, bar - 6, 24, Kit.BLACK, Kit.RIGHT, 500, w * 0.36f - 70);
            float ly = split + 6, lh = h - ly - 76;
            Kit.rect(c, 0, ly, side, lh, p.structure2);
            if (o.decor) {
                Kit.rect(c, 12, ly + 12, side - 24, lh - 24, Kit.BLACK);
                decor(c, 14, ly + 14, side - 28, lh - 28, s, p, 13);
            } else Kit.text(c, "0" + Math.round(side * 3.7f), side - 10, ly + lh - 10, 18, Kit.BLACK, Kit.RIGHT, 500, 0);
            Kit.elbow(c, 0, h, side, 70, bar, w * (port ? 0.3f : 0.36f), 70, p.structure, "bl", -1);
            Kit.pill(c, w - 40, h - bar, 40, bar, p.structure, false, true);
        }
    }

    // ---------------- DOCKED (the overlay is the bar: x 0, y 0) ----------------
    static final class Header extends Frame {
        Header() { super("header", "Header bar", true, "level"); }

        @Override float dockedHeight() { return 104; }

        @Override void layout(float w, float h) {
            slots.clear();
            slot("state", 12, 8, 230, 32, Modules.STATE, "header");
            slot("level", 252, 12, w - 264, 24, Modules.LEVEL, "meter");
            slot("answer", 30, 48, w - 42, h - 56, Modules.ANSWER, "fade");
        }

        @Override void draw(Canvas c, float w, float h, Turn s, Palette p, Options o) {
            Kit.rect(c, 0, 0, w, h, Kit.rgba(Kit.BLACK, 0.92f));
            Kit.rect(c, 12, 48, 4, h - 58, p.structure2);
        }
    }

    /** A small bracket (the Briefing bracket in miniature): its spine holds the level. */
    static final class BracketBar extends Frame {
        static final float SP = 60;

        BracketBar() { super("bracketbar", "Bracket bar", true, "level"); }

        @Override float dockedHeight() { return 124; }

        @Override void layout(float w, float h) {
            slots.clear();
            slot("level", 10, 30, SP - 20, h - 60, Modules.LEVEL, "ladder");
            slot("state", SP + 26, 20, 240, 30, Modules.STATE, "header");
            slot("answer", SP + 26, 56, w - SP - 38, h - 70, Modules.ANSWER, "fade");
        }

        @Override void draw(Canvas c, float w, float h, Turn s, Palette p, Options o) {
            Kit.rect(c, SP, 0, w - SP, h, Kit.rgba(Kit.BLACK, 0.92f));
            Kit.elbow(c, 0, 0, SP, h / 2, 10, 140, 30, p.structure2, "tl", 14);
            Kit.elbow(c, 0, h, SP, h / 2, 10, 140, 30, p.structure2, "bl", 14);
            Kit.sweep(c, SP + 8, 16, 120, h / 2 - 16, 16, p.structure, 2, "tl");
            Kit.sweep(c, SP + 8, h - 16, 120, h / 2 - 16, 16, p.structure, 2, "bl");
            Kit.rect(c, 6, 26, SP - 12, h - 52, Kit.BLACK);
        }
    }

    static final class PillBar extends Frame {
        PillBar() { super("pillbar", "Pill bar", true, "level"); }

        @Override float dockedHeight() { return 64; }

        @Override void layout(float w, float h) {
            slots.clear();
            slot("state", 0, 0, 160, h, Modules.STATE, "pill");
            slot("answer", 172, 8, w - 344, h - 16, Modules.ANSWER, "ticker");
            slot("level", w - 160, 12, 120, h - 24, Modules.LEVEL, "ladder");
        }

        @Override void draw(Canvas c, float w, float h, Turn s, Palette p, Options o) {
            float mx = 166, mw = w - 332;
            Kit.rect(c, mx, 0, mw, h, Kit.BLACK);
            Kit.rect(c, mx, 0, mw, 6, p.structure);
            Kit.rect(c, mx, h - 6, mw, 6, p.structure);
            Kit.rect(c, w - 166, 0, 132, h, Kit.BLACK);
            Kit.pill(c, w - 34, 0, 34, h, p.structure, false, true);
        }
    }

    static final class Strip extends Frame {
        Strip() { super("strip", "Strip", true, "level"); }

        @Override float dockedHeight() { return 84; }

        @Override void layout(float w, float h) {
            slots.clear();
            slot("state", 82, 12, 136, h - 24, Modules.STATE, "pair");
            slot("answer", 236, 10, w - 236 - 110, h - 20, Modules.ANSWER, "fade");
            slot("level", w - 100, 0, 54, h, Modules.LEVEL, "block");
        }

        @Override void draw(Canvas c, float w, float h, Turn s, Palette p, Options o) {
            Kit.pill(c, 0, 0, 72, h, p.structure, true, false);
            Kit.rect(c, 76, 0, 146, h, Kit.BLACK);
            Kit.rect(c, 76, 0, 146, 6, p.structure);
            Kit.rect(c, 76, h - 6, 146, 6, p.structure);
            Kit.text(c, Kit.pad2(Math.round(s.lvl * 99)), 64, 36, 26, Kit.BLACK, Kit.RIGHT, 500, 0);
            Kit.text(c, "008", 64, 70, 22, Kit.BLACK, Kit.RIGHT, 500, 0);
            float mx = 226, mw = w - 226 - 106;
            Kit.rect(c, mx, 0, mw, h, Kit.BLACK);
            Kit.rect(c, mx, 0, mw, 6, p.structure2);
            Kit.rect(c, mx, h - 6, mw, 6, p.structure2);
            Kit.rect(c, w - 104, 0, 58, h, Kit.BLACK);
            Kit.pill(c, w - 40, 0, 40, h, p.structure2, false, true);
        }
    }
}
