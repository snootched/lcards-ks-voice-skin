// SPDX-License-Identifier: Apache-2.0
package ca.unimatrix01.lcards.voiceskin;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Typeface;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The drawing kit, ported from preview/kit.js: rects, pills, elbows, sweeps,
 * text and the number cascade. Everything is in dp; the view scales the canvas
 * by the display density once. Main thread only (shared paint and path).
 * {@link #alpha} multiplies every colour, like the canvas's globalAlpha.
 */
final class Kit {
    static final int BLACK = Color.BLACK;
    // Swapped from the font thread when the Font setting picks an LCARdS font (FontLink).
    static volatile Typeface regular = Typeface.DEFAULT;
    static volatile Typeface medium = Typeface.DEFAULT_BOLD;
    /** The font's size from the LCARdS Fonts tab (size_adjust), 1 for Antonio. */
    static volatile float fontScale = 1;
    /**
     * Antonio, the font the layouts were drawn for (set once the bundled font loads). Text
     * without a width of its own is never drawn wider than Antonio would draw it, so a
     * wider font from LCARdS (Michroma) shrinks to fit the label, number or code's place.
     */
    static volatile Typeface designRegular, designMedium;
    /** maxW for text already laid out for the current font (wrapped lines, a ticker): no cap. */
    static final float FREE = -1;
    private static final Paint DESIGN = new Paint(Paint.ANTI_ALIAS_FLAG);
    static float alpha = 1;

    private static final Paint FILL = new Paint(Paint.ANTI_ALIAS_FLAG);
    private static final Paint STROKE = new Paint(Paint.ANTI_ALIAS_FLAG);
    private static final Paint TEXT = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
    private static final Path PATH = new Path();
    private static final RectF OVAL = new RectF();
    private static final Rect BOUNDS = new Rect();

    static {
        FILL.setStyle(Paint.Style.FILL);
        STROKE.setStyle(Paint.Style.STROKE);
    }

    private Kit() {}

    static int withAlpha(int col) {
        return alpha >= 1 ? col : (col & 0x00FFFFFF) | (Math.round(Color.alpha(col) * Math.max(0, alpha)) << 24);
    }

    static int rgba(int col, float a) {
        return (col & 0x00FFFFFF) | (Math.round(255 * a) << 24);
    }

    /** Mixes two colours, t from 0 to 1. */
    static int lerp(int a, int b, float t) {
        int r = Math.round(Color.red(a) * (1 - t) + Color.red(b) * t);
        int g = Math.round(Color.green(a) * (1 - t) + Color.green(b) * t);
        int bl = Math.round(Color.blue(a) * (1 - t) + Color.blue(b) * t);
        return Color.rgb(r, g, bl);
    }

    /** Deterministic noise in 0..1. */
    static float hash(int i) {
        int x = i * 374761393;
        x = (x ^ (x >>> 13)) * 1274126177;
        x ^= x >>> 16;
        return (x & 0xFFFFFFFFL) / 4294967295f;
    }

    // ---------- shapes ----------
    static void rect(Canvas c, float x, float y, float w, float h, int col) {
        if (w <= 0 || h <= 0) return;
        FILL.setColor(withAlpha(col));
        c.drawRect(x, y, x + w, y + h, FILL);
    }

    private static void arc(Path p, float cx, float cy, float r, float startDeg, float sweepDeg) {
        OVAL.set(cx - r, cy - r, cx + r, cy + r);
        p.arcTo(OVAL, startDeg, sweepDeg, false);
    }

    /** A bar with round ends on the sides asked for. */
    static void pill(Canvas c, float x, float y, float w, float h, int col, boolean left, boolean right) {
        if (w <= 0 || h <= 0) return;
        float r = Math.min(h / 2, left && right ? w / 2 : w);
        Path p = PATH;
        p.reset();
        p.moveTo(x + (left ? r : 0), y);
        p.lineTo(x + w - (right ? r : 0), y);
        if (right) arc(p, x + w - r, y + r, r, -90, 180); else p.lineTo(x + w, y + h);
        p.lineTo(x + (left ? r : 0), y + h);
        if (left) arc(p, x + r, y + r, r, 90, 180); else p.lineTo(x, y);
        p.close();
        FILL.setColor(withAlpha(col));
        c.drawPath(p, FILL);
    }

    static void line(Canvas c, float x1, float y1, float x2, float y2, int col, float w) {
        STROKE.setColor(withAlpha(col));
        STROKE.setStrokeWidth(w);
        c.drawLine(x1, y1, x2, y2, STROKE);
    }

    static void ring(Canvas c, float x, float y, float r, int col, float w) {
        STROKE.setColor(withAlpha(col));
        STROKE.setStrokeWidth(w);
        c.drawCircle(x, y, r, STROKE);
    }

    static void dot(Canvas c, float x, float y, float r, int col) {
        FILL.setColor(withAlpha(col));
        c.drawCircle(x, y, r, FILL);
    }

    static void tri(Canvas c, float x, float y, float s, int col, boolean down) {
        Path p = PATH;
        p.reset();
        p.moveTo(x - s, y);
        p.lineTo(x + s, y);
        p.lineTo(x, y + (down ? s : -s));
        p.close();
        FILL.setColor(withAlpha(col));
        c.drawPath(p, FILL);
    }

    /** Corner brackets [ ] round a box. */
    static void brackets(Canvas c, float x, float y, float w, float h, int col, float arm, float lw) {
        Path p = PATH;
        p.reset();
        p.moveTo(x + arm, y); p.lineTo(x, y); p.lineTo(x, y + h); p.lineTo(x + arm, y + h);
        p.moveTo(x + w - arm, y); p.lineTo(x + w, y); p.lineTo(x + w, y + h); p.lineTo(x + w - arm, y + h);
        STROKE.setColor(withAlpha(col));
        STROKE.setStrokeWidth(lw);
        c.drawPath(p, STROKE);
    }

    static void grid(Canvas c, float x, float y, float w, float h, int nx, int ny, int col, float lw) {
        STROKE.setColor(withAlpha(col));
        STROKE.setStrokeWidth(lw);
        for (int i = 0; i <= nx; i++) c.drawLine(x + i * w / nx, y, x + i * w / nx, y + h, STROKE);
        for (int j = 0; j <= ny; j++) c.drawLine(x, y + j * h / ny, x + w, y + j * h / ny, STROKE);
    }

    static void fillPath(Canvas c, Path p, int col) {
        FILL.setColor(withAlpha(col));
        c.drawPath(p, FILL);
    }

    static void strokePath(Canvas c, Path p, int col, float w) {
        STROKE.setColor(withAlpha(col));
        STROKE.setStrokeWidth(w);
        c.drawPath(p, STROKE);
    }

    /** Mirrors for the corner a shape sits in: tl, tr, bl or br. */
    private static void corner(Canvas c, float x, float y, String dir) {
        c.translate(x, y);
        c.scale(dir.indexOf('r') >= 0 ? -1 : 1, dir.indexOf('b') >= 0 ? -1 : 1);
    }

    /**
     * Elbow: a vertical arm (width aw, length al) bending into a horizontal arm
     * (height bh, length bl) with outer radius ro and inner radius ri (negative:
     * the uniform bend, ro less the thinner arm).
     */
    static void elbow(Canvas c, float x, float y, float aw, float al, float bh, float bl, float ro, int col, String dir, float ri) {
        if (ri < 0) ri = Math.max(4, ro - Math.min(aw, bh));
        c.save();
        corner(c, x, y, dir);
        Path p = PATH;
        p.reset();
        p.moveTo(0, al);
        p.lineTo(0, ro);
        arc(p, ro, ro, ro, 180, 90);
        p.lineTo(bl, 0);
        p.lineTo(bl, bh);
        p.lineTo(aw + ri, bh);
        arc(p, aw + ri, bh + ri, ri, 270, -90);
        p.lineTo(aw, al);
        p.close();
        FILL.setColor(withAlpha(col));
        c.drawPath(p, FILL);
        c.restore();
    }

    /** A thin open sweep: a stroked quarter round joining a vertical run (h) and a horizontal run (w). */
    static void sweep(Canvas c, float x, float y, float w, float h, float r, int col, float lw, String dir) {
        c.save();
        corner(c, x, y, dir);
        Path p = PATH;
        p.reset();
        p.moveTo(0, h);
        p.lineTo(0, r);
        arc(p, r, r, r, 180, 90);
        p.lineTo(w, 0);
        STROKE.setColor(withAlpha(col));
        STROKE.setStrokeWidth(lw);
        c.drawPath(p, STROKE);
        c.restore();
    }

    // ---------- text ----------
    static final int LEFT = 0, RIGHT = 1, CENTER = 2;

    static Paint font(float size, int weight) {
        TEXT.setTypeface(weight >= 500 ? medium : regular);
        TEXT.setTextSize(size * fontScale);
        return TEXT;
    }

    static float measure(String s, float size, int weight) {
        return font(size, weight).measureText(s);
    }

    /**
     * Text with its baseline at y. It shrinks to maxW when wider; with maxW 0 to the width
     * Antonio would take (the space the layout was drawn for); with {@link #FREE} it isn't
     * limited (text already laid out for the current font).
     */
    static void text(Canvas c, String s, float x, float y, float size, int col, int align, int weight, float maxW) {
        if (s == null || s.isEmpty() || size <= 0) return;
        Paint p = font(size, weight);
        if (maxW > 0) {
            float w = p.measureText(s);
            if (w > maxW) p.setTextSize(p.getTextSize() * maxW / w);
        } else if (maxW == 0) {
            Typeface design = weight >= 500 ? designMedium : designRegular;
            if (design != null && design != p.getTypeface()) {
                DESIGN.setTypeface(design);
                DESIGN.setTextSize(size);
                float room = DESIGN.measureText(s), w = p.measureText(s);
                if (room > 0 && w > room) p.setTextSize(p.getTextSize() * room / w);
            }
        }
        p.setColor(withAlpha(col));
        p.setTextAlign(align == RIGHT ? Paint.Align.RIGHT : align == CENTER ? Paint.Align.CENTER : Paint.Align.LEFT);
        c.drawText(s, x, y, p);
    }

    static void text(Canvas c, String s, float x, float y, float size, int col, int align) {
        text(c, s, x, y, size, col, align, 400, 0);
    }

    /** The font size whose capital letters are capH tall (a title as tall as the bar beside it). */
    static float capSize(float capH, int weight) {
        // "HO": round letters rise above a flat one in some fonts (Michroma), and a title
        // flush with the screen's edge would lose their tops
        font(100, weight).getTextBounds("HO", 0, 2, BOUNDS);
        return BOUNDS.height() > 0 ? capH * 100 / BOUNDS.height() : capH * 1.3f;
    }

    private static final Map<String, List<String>> WRAPS = new HashMap<>();

    /** Word wrap to width w; the last few results are kept (text changes rarely, frames are many). */
    static List<String> wrap(String str, float w, float size, int weight) {
        String key = Math.round(w) + "/" + Math.round(size * 10) + "/" + weight + "/" + str;
        List<String> got = WRAPS.get(key);
        if (got != null) return got;
        Paint p = font(size, weight);
        List<String> out = new ArrayList<>();
        StringBuilder line = new StringBuilder();
        for (String word : str.trim().split("\\s+")) {
            if (word.isEmpty()) continue;
            String t = line.length() == 0 ? word : line + " " + word;
            if (line.length() > 0 && p.measureText(t) > w) {
                out.add(line.toString());
                line.setLength(0);
                line.append(word);
            } else {
                line.setLength(0);
                line.append(t);
            }
        }
        if (line.length() > 0) out.add(line.toString());
        if (WRAPS.size() > 24) WRAPS.clear();
        WRAPS.put(key, out);
        return out;
    }

    // ---------- number cascade ----------
    /** The data grid's cascade-color default row timing: duration and delay in seconds. */
    private static final float[][] CASCADE_ROWS = {{3, .1f}, {3, .2f}, {4, .3f}, {4, .4f}, {4, .5f}, {2, .6f}, {2, .7f}, {2, .8f}};

    /** A row's colour: start (long dwell), mid (snap), end, ping-pong. */
    static int cascadeColor(float t, int row, int[] cols) {
        float[] r = CASCADE_ROWS[row % 8];
        float u = (Math.max(0, t - r[1]) / r[0]) % 2;
        if (u > 1) u = 2 - u;
        if (u < 0.75f) return cols[0];
        if (u < 0.8f) return lerp(cols[0], cols[1], (u - 0.75f) / 0.05f);
        if (u < 0.9f) return cols[1];
        if (u < 0.95f) return lerp(cols[1], cols[2], (u - 0.9f) / 0.05f);
        return cols[2];
    }

    private static final Map<Integer, String> DIGITS = new HashMap<>();

    private static String digits(int r, int k, int len) {
        int key = (r * 997 + k) * 8 + len;
        String v = DIGITS.get(key);
        if (v == null) {
            StringBuilder b = new StringBuilder(String.valueOf((int) Math.floor(hash(r * 31 + k * 17 + 5) * 1e6)));
            while (b.length() < 6) b.insert(0, '0');
            v = b.substring(0, len);
            if (DIGITS.size() > 4000) DIGITS.clear();
            DIGITS.put(key, v);
        }
        return v;
    }

    /**
     * Data on black, never boxed: columns of right-aligned groups of 2 to 6
     * digits. A big cascade breaks into blocks: a gap column every ~12 columns,
     * a gap row every 7 rows. The digits stay put; each row's colour cycles.
     */
    static void cascade(Canvas c, float x, float y, float w, float h, float t, int[] cols, float size, float speed) {
        float lh = size * 1.2f;
        int rows = (int) Math.floor(h / lh);
        if (rows <= 0) return;
        int blocksR = rows > 9 ? (int) Math.ceil((rows + 1) / 8f) : 1;
        int perR = (rows - (blocksR - 1)) / blocksR;
        int n0 = Math.max(1, Math.round(w / (size * 3.2f)));
        int blocksC = n0 > 14 ? (int) Math.ceil((n0 + 1) / 13f) : 1;
        int n = n0 - (blocksC - 1), perC = (int) Math.ceil(n / (float) blocksC);
        float cw = w / n0;
        // Digits as wide as the font draws them (a wide font from LCARdS, such as Michroma,
        // would otherwise run the columns together); each group is also fitted to its column.
        float digit = Math.max(size * 0.35f, measure("0", size, 400));
        int most = Math.max(2, (int) Math.floor((cw - 6) / digit));
        for (int r = 0, rr = 0; r < rows; r++) {
            if (blocksR > 1 && r % (perR + 1) == perR) continue;
            if (blocksR > 1 && r / (perR + 1) >= blocksR) break;
            int col = cascadeColor(t * speed, rr, cols);
            for (int k = 0; k < n; k++) {
                int slotK = k + k / perC;
                int len = Math.min(most, 2 + (int) Math.floor(hash(k * 7 + 3) * 3 + hash(r * 13 + k) * 2));
                text(c, digits(r, k, len), x + (slotK + 1) * cw - 4, y + (r + 1) * lh, size, col, RIGHT, 400, cw - 6);
            }
            rr++;
        }
    }

    static String pad2(int v) {
        return v < 10 ? "0" + v : String.valueOf(v);
    }
}
