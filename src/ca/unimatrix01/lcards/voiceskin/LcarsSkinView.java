// SPDX-License-Identifier: Apache-2.0
package ca.unimatrix01.lcards.voiceskin;

import android.content.Context;
import android.graphics.Canvas;
import android.os.SystemClock;
import android.view.View;
import java.util.Map;
import me.jxl.kiosk.plugins.KsTheme;

/**
 * Draws one look (full screen or docked): the frame the settings pick, then a
 * module in each of its slots, clipped to the slot. Works in dp: the canvas is
 * scaled by the display density once per frame.
 *
 * Main thread only. The turn arrives through SkinState's volatile fields and
 * is copied into a Turn each frame; the frame object is rebuilt only when the
 * settings or the size change. A failure draws nothing more instead of
 * crashing the app.
 */
final class LcarsSkinView extends View {
    private final SkinState state;
    private final boolean docked;
    private final Turn turn = new Turn();
    private KsTheme theme;
    private Frames.Frame frame;
    private SkinConfig config;
    private float laidW, laidH;
    private Frames.Options options;
    private long start, last;
    private String answerSeen = "";
    private long answerAt;
    private boolean running = true;
    private boolean failed;

    LcarsSkinView(Context context, KsTheme theme, SkinState state, boolean docked) {
        super(context);
        this.theme = theme;
        this.state = state;
        this.docked = docked;
    }

    void restyle(KsTheme next) {
        theme = next;
        invalidate();
    }

    void stopDrawing() {
        running = false;
    }

    private float density() {
        return getResources().getDisplayMetrics().density;
    }

    /** The frame the settings pick for this look, rebuilt when they change. */
    private Frames.Frame frame() {
        SkinConfig now = state.config;
        if (now != config || frame == null) {
            config = now;
            String key = now.frameKey(docked);
            if (frame == null || !frame.key.equals(key)) {
                frame = Frames.create(key);
                laidW = laidH = -1;
                requestLayout();
            }
            options = new Frames.Options(now.title, now.decor);
        }
        return frame;
    }

    @Override protected void onMeasure(int widthSpec, int heightSpec) {
        if (!docked) {
            super.onMeasure(widthSpec, heightSpec);
            return;
        }
        // The docked look is a bar: at most MAX_DOCKED dp wide, as tall as its frame.
        float d = density();
        int avail = MeasureSpec.getSize(widthSpec);
        int w = Math.round(Math.min(Frames.MAX_DOCKED * d, avail > 0 ? avail : Frames.MAX_DOCKED * d));
        int h = Math.round(frame().dockedHeight() * d);
        setMeasuredDimension(w, h);
    }

    @Override protected void onWindowVisibilityChanged(int visibility) {
        super.onWindowVisibilityChanged(visibility);
        running = visibility == VISIBLE;
        if (running) invalidate();
    }

    @Override protected void onDraw(Canvas canvas) {
        if (failed) return;
        try {
            draw(canvas, SystemClock.uptimeMillis());
            if (running) postInvalidateOnAnimation();
        } catch (RuntimeException error) {
            // An exception here would crash the app: draw nothing more this session.
            failed = true;
            Kit.alpha = 1;
            java.util.function.Consumer<String> log = state.log;
            if (log != null) log.accept("Voice skin stopped drawing: " + error + " at " + (error.getStackTrace().length > 0 ? error.getStackTrace()[0] : "?"));
        }
    }

    private void fill(long now) {
        if (start == 0) start = now;
        Turn s = turn;
        s.dt = last == 0 ? 0 : Math.min(0.1f, (now - last) / 1000f);
        last = now;
        s.t = (now - start) / 1000f;
        String voice = state.voiceState;
        s.state = state.announcement && !"idle".equals(voice) ? "announcement" : voice;
        float raw = state.reactive && s.talking() ? state.level : 0;
        s.lvl += (raw - s.lvl) * Math.min(1f, s.dt * 18f);
        s.avg += (s.lvl - s.avg) * Math.min(1f, s.dt * 2f);
        s.push(s.lvl);
        s.cmd = state.command;
        String ans = state.answer;
        if (!ans.equals(answerSeen)) {
            answerSeen = ans;
            answerAt = now;
        }
        s.ans = ans;
        Boolean said = state.streaming;
        s.streaming = said != null ? said : "responding".equals(voice) && now - answerAt < 800;
        s.tools = state.tools;
        s.sc = state.textScale;
        s.bg = state.background != null ? state.background : 0.86f;
        s.speaker = state.speaker;
        Integer spoke = state.speakerColor;
        s.speakerColor = spoke != null ? spoke : 0;
    }

    private void draw(Canvas canvas, long now) {
        Frames.Frame f = frame();
        fill(now);
        float d = density(), w = getWidth() / d, h = getHeight() / d;
        if (w <= 0 || h <= 0) return;
        if (w != laidW || h != laidH) {
            f.layout(w, h);
            laidW = w;
            laidH = h;
        }
        Palette p = config.colours(state.palette);
        canvas.save();
        canvas.scale(d, d);
        turn.nameOnState = f.slots.get("command") == null; // no command place: the state names the speaker
        f.draw(canvas, w, h, turn, p, options);
        for (Map.Entry<String, Frames.Slot> e : f.slots.entrySet()) {
            Frames.Slot sl = e.getValue();
            Modules.Module m = Modules.find(sl.kind, config.module(f, e.getKey()));
            if (m == null) continue;
            canvas.save();
            canvas.clipRect(sl.box.x, sl.box.y, sl.box.x + sl.box.w, sl.box.y + sl.box.h);
            m.draw.draw(canvas, sl.box, turn, p);
            Kit.alpha = 1;
            canvas.restore();
        }
        canvas.restore();
    }
}
