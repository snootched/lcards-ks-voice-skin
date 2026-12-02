// SPDX-License-Identifier: Apache-2.0
package ca.unimatrix01.lcards.voiceskin;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Presets (preview/presets.js): a named frame with a module per slot, the
 * starting point a user picks in the plugin's settings. Every slot can still
 * be changed in the settings; a preset only sets the defaults. Presets carry
 * no colours: those come from LCARdS.
 */
final class Presets {
    static final class Preset {
        final String key, name, frame;
        /** slot name -> module key */
        final Map<String, String> slots;

        Preset(String key, String name, String frame, String... pairs) {
            this.key = key;
            this.name = name;
            this.frame = frame;
            Map<String, String> m = new LinkedHashMap<>();
            for (int i = 0; i < pairs.length; i += 2) m.put(pairs[i], pairs[i + 1]);
            this.slots = Collections.unmodifiableMap(m);
        }
    }

    /** By name (the settings value), in the settings' order. */
    static final Map<String, Preset> FULL = new LinkedHashMap<>();
    static final Map<String, Preset> DOCKED = new LinkedHashMap<>();

    private static void full(Preset p) { FULL.put(p.name, p); }

    private static void docked(Preset p) { DOCKED.put(p.name, p); }

    static {
        full(new Preset("comm-wave", "Comm wave", "deck", "wave", "comb", "state", "pair", "command", "line", "answer", "fade", "tools", "rows"));
        full(new Preset("crystal", "Crystal lattice", "deck", "wave", "spectrum", "state", "header", "command", "pair", "answer", "fade", "tools", "rows"));
        full(new Preset("briefing", "Briefing", "bracket", "level", "ladder", "state", "blocks", "command", "bar", "answer", "fade", "tools", "steps"));
        full(new Preset("helix", "Helix", "bracket", "level", "helix", "state", "header", "command", "line", "answer", "pages", "tools", "steps"));
        full(new Preset("vital-scan", "Vital scan", "scan", "band", "band", "state", "blocks", "scope", "comb", "command", "line", "answer", "fade"));
        full(new Preset("matrix-scan", "Matrix scan", "scan", "band", "band", "state", "blocks", "scope", "matrix", "command", "pair", "answer", "fade"));
        full(new Preset("console", "Console", "frame", "state", "blocks", "level", "meter", "command", "line", "answer", "fade"));
        docked(new Preset("header-bar", "Header bar", "header", "state", "header", "level", "meter", "answer", "fade"));
        docked(new Preset("bracket-bar", "Bracket bar", "bracketbar", "level", "ladder", "state", "header", "answer", "fade"));
        docked(new Preset("pill-bar", "Pill bar", "pillbar", "state", "pill", "answer", "ticker", "level", "ladder"));
        docked(new Preset("strip", "Strip", "strip", "state", "pair", "answer", "fade", "level", "block"));
    }

    private Presets() {}
}
