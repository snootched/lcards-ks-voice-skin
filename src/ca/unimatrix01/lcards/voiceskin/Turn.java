// SPDX-License-Identifier: Apache-2.0
package ca.unimatrix01.lcards.voiceskin;

import java.util.Collections;
import java.util.List;

/**
 * One frame's view of the turn, as the modules read it (the preview's `s`).
 * The view fills it on the main thread before each frame; modules only read.
 */
final class Turn {
    /** Seconds since the view started drawing. */
    float t;
    float dt;
    /** listening, processing, responding, idle or announcement. */
    String state = "idle";
    /** Eased level 0..1 and its slow average. */
    float lvl;
    float avg;
    /** Level history, oldest first; histLen entries are valid. */
    final float[] hist = new float[600];
    int histLen;
    String cmd = "";
    String ans = "";
    List<String> tools = Collections.emptyList();
    /** The answer is still arriving. */
    boolean streaming;
    /** Text scale from the Voice Satellite appearance settings. */
    float sc = 1;
    /** Backdrop opacity for the full look. */
    float bg = 0.86f;
    /** Who is talking, empty when nobody known or not shown. */
    String speaker = "";
    /** Ground Control's colour for the speaker; 0 to use the Speaker colour role. */
    int speakerColor;
    /** The frame has no command place, so the state module names the speaker. */
    boolean nameOnState;

    /** The colour to draw the speaker's name in. */
    int speakerColour(Palette p) {
        return speakerColor != 0 ? speakerColor : p.speaker;
    }

    void push(float level) {
        if (histLen < hist.length) {
            hist[histLen++] = level;
        } else {
            System.arraycopy(hist, 1, hist, 0, hist.length - 1);
            hist[hist.length - 1] = level;
        }
    }

    /** History sample i places back from the newest (0 = newest); 0 before there was any. */
    float back(int i) {
        int at = histLen - 1 - i;
        return at >= 0 ? hist[at] : 0;
    }

    boolean talking() {
        return "listening".equals(state) || "responding".equals(state) || "announcement".equals(state);
    }
}
