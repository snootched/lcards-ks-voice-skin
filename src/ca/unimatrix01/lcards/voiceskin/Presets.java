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

    /**
     * The preset pickers' second lines: the look and what the preset draws (the captions of
     * the LCARdS docs' preset pictures). By name.
     */
    static final Map<String, String[]> ABOUT = new LinkedHashMap<>();

    static {
        ABOUT.put("Comm wave", new String[] {"Picard", "A moving comb of bars along the top, the answer below"});
        ABOUT.put("Crystal lattice", new String[] {"Picard", "A fine spectrum with ring markers along the top"});
        ABOUT.put("Briefing", new String[] {"Picard", "A bracket frame with a ladder level and the question on a light bar"});
        ABOUT.put("Helix", new String[] {"Picard", "A bracket frame with a turning double helix"});
        ABOUT.put("Vital scan", new String[] {"Classic", "Number cascades, a coloured band and a scope with a voice comb"});
        ABOUT.put("Matrix scan", new String[] {"Classic", "A scope showing a matrix scan with brackets"});
        ABOUT.put("Console", new String[] {"Classic", "An elbow frame with phase blocks and a segmented meter"});
        ABOUT.put("Header bar", new String[] {"Picard", "A black bar with the state and a segmented meter above the answer"});
        ABOUT.put("Bracket bar", new String[] {"Picard", "A bar with a bracket and a ladder, the state and the answer"});
        ABOUT.put("Pill bar", new String[] {"Classic", "A pill-shaped bar with the state and the answer as a scrolling line"});
        ABOUT.put("Strip", new String[] {"Classic", "A bar with rounded ends, the state as a word pair and the answer beside it"});
    }

    /** The choices for a preset picker (full_preset, docked_preset): grouped by look, with a second line. */
    static java.util.List<Map<String, Object>> choices(Map<String, Preset> presets) {
        java.util.List<Map<String, Object>> out = new java.util.ArrayList<>();
        for (String name : presets.keySet()) {
            String[] about = ABOUT.getOrDefault(name, new String[] {"", ""});
            Map<String, Object> c = new LinkedHashMap<>();
            c.put("id", name);
            c.put("label", name);
            c.put("group", about[0]);
            c.put("detail", about[1]);
            out.add(c);
        }
        return out;
    }

    private Presets() {}
}
