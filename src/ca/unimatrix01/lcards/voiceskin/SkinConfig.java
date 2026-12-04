// SPDX-License-Identifier: Apache-2.0
package ca.unimatrix01.lcards.voiceskin;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The plugin's settings, read once per configure(). Each look (full screen,
 * docked) has a preset plus one override per slot; an override left at "From
 * preset" takes the preset's module when the frame is the preset's own, and
 * the frame's default otherwise. The setting for a frame's main level slot is
 * "level" whatever the slot is called; other slots are named by their own key.
 * Immutable, so the view reads it without locking.
 */
final class SkinConfig {
    static final String FROM_PRESET = "From preset";
    static final String HIDDEN = "Hidden";
    static final String DEFAULT_TITLE = "VOICE INTERFACE";
    static final String FROM_DASHBOARD = "From dashboard";
    static final String CUSTOM = "Custom";

    /**
     * The colour settings, in Palette.values() order: key, title, description.
     * Each is a select (FROM_DASHBOARD, a dashboard colour by its title, or
     * CUSTOM) plus a colour picker key + "_custom" shown for CUSTOM.
     */
    static final String[][] COLOURS = {
        {"color_frame", "Frame", "Sweeps, elbows and the main bars."},
        {"color_frame2", "Frame 2", "Second frame colour: bands, labels and quieter bars."},
        {"color_inactive", "Inactive", "Unlit blocks and empty segments."},
        {"color_accent", "Accent", "Highlights, such as the title and the processing blink."},
        {"color_readings", "Readings", "Live readings: scopes, readouts and number cascades."},
        {"color_readings2", "Readings 2", "Second readings colour, mixed in with Readings."},
        {"color_text", "Text", "The conversation: your command and the answer."},
        {"color_alert", "Alert", "The warning end of meters and bands."},
        {"color_listen", "Voice level: you", "The voice level and state while you speak. From dashboard is the Readings colour."},
        {"color_speak", "Voice level: assistant", "The voice level and state while the assistant speaks. From dashboard is the Readings 2 colour."},
        {"color_speaker", "Who is talking", "The name of the person talking, when Ground Control's colour for them isn't known. From dashboard is the Accent colour."},
    };

    /** Setting keys per look: setting suffix -> the module kind it lists. */
    static final String[][] FULL_SLOTS = {{"level", Modules.LEVEL}, {"scope", Modules.LEVEL}, {"state", Modules.STATE}, {"command", Modules.COMMAND}, {"answer", Modules.ANSWER}, {"tools", Modules.TOOLS}};
    static final String[][] DOCKED_SLOTS = {{"level", Modules.LEVEL}, {"state", Modules.STATE}, {"answer", Modules.ANSWER}};
    /** Slots that can be hidden (optional in every frame that has them). */
    static final List<String> HIDEABLE = Collections.unmodifiableList(java.util.Arrays.asList("scope", "tools"));

    final Presets.Preset full, docked;
    /** Frame key overrides, or null for the preset's. */
    final String fullFrame, dockedFrame;
    /** slot setting -> module key, or HIDDEN; missing for "From preset". */
    final Map<String, String> fullPicks, dockedPicks;
    final boolean decor;
    final String title;
    /** The LCARdS device name of this kiosk's dashboard; empty: the kiosk's own name. */
    final String lcardsDevice;
    /** Show who is talking (Ground Control Voice Match). */
    final boolean speakerShow;
    /** The Speaker sensor's entity id; empty: sensor.<kiosk name>_speaker. */
    final String speakerSensor;
    /** The Font setting: an LCARdS font key, or empty / "antonio" for the built-in Antonio. */
    final String font;
    /** Per COLOURS entry: -1 from the dashboard, 0..7 a dashboard role, or CUSTOM_SOURCE with the colour in custom[]. */
    final int[] colourSource = new int[COLOURS.length];
    final int[] custom = new int[COLOURS.length];
    static final int CUSTOM_SOURCE = 100;

    static final SkinConfig DEFAULT = from(Collections.<String, Object>emptyMap());

    private SkinConfig(Map<String, Object> settings) {
        full = pick(Presets.FULL, settings.get("full_preset"));
        docked = pick(Presets.DOCKED, settings.get("docked_preset"));
        // The per-part settings count only with "Change parts of the preset" on, so a
        // hidden setting never changes the look behind the person's back.
        boolean fullParts = Boolean.TRUE.equals(settings.get("full_custom"));
        boolean dockedParts = Boolean.TRUE.equals(settings.get("docked_custom"));
        fullFrame = fullParts ? frame(settings.get("full_frame"), Frames.FULL) : null;
        dockedFrame = dockedParts ? frame(settings.get("docked_frame"), Frames.DOCKED) : null;
        fullPicks = fullParts ? picks(settings, "full_", FULL_SLOTS) : Collections.<String, String>emptyMap();
        dockedPicks = dockedParts ? picks(settings, "docked_", DOCKED_SLOTS) : Collections.<String, String>emptyMap();
        decor = !Boolean.FALSE.equals(settings.get("numbers"));
        Object t = settings.get("title");
        title = t instanceof String && !((String) t).trim().isEmpty() ? ((String) t).trim().toUpperCase() : DEFAULT_TITLE;
        Object d = settings.get("lcards_device");
        lcardsDevice = d instanceof String ? ((String) d).trim() : "";
        speakerShow = !Boolean.FALSE.equals(settings.get("speaker_show"));
        Object ss = settings.get("speaker_sensor");
        speakerSensor = ss instanceof String ? ((String) ss).trim() : "";
        Object f = settings.get("font");
        font = f instanceof String ? ((String) f).trim() : "";
        for (int i = 0; i < COLOURS.length; i++) {
            colourSource[i] = -1;
            Object v = settings.get(COLOURS[i][0]);
            if (CUSTOM.equals(v)) {
                Integer c = parseColour(settings.get(COLOURS[i][0] + "_custom"));
                if (c != null) { colourSource[i] = CUSTOM_SOURCE; custom[i] = c; }
                continue;
            }
            for (int r = 0; r < 8; r++) if (COLOURS[r][1].equals(v)) colourSource[i] = r;
        }
    }

    /** #RRGGBB (or #RGB) as an opaque colour; null when it isn't one. */
    static Integer parseColour(Object v) {
        if (!(v instanceof String)) return null;
        String h = ((String) v).trim();
        if (h.startsWith("#")) h = h.substring(1);
        if (h.length() == 3) h = "" + h.charAt(0) + h.charAt(0) + h.charAt(1) + h.charAt(1) + h.charAt(2) + h.charAt(2);
        if (h.length() != 6) return null;
        try { return 0xFF000000 | Integer.parseInt(h, 16); } catch (NumberFormatException e) { return null; }
    }

    private Palette lastIn, lastOut;

    /**
     * The palette drawn: the dashboard's (or the defaults) with the colour
     * settings applied. A dashboard colour picked by name is the dashboard's
     * own value, so it still follows the alert mode; a custom colour is fixed.
     */
    synchronized Palette colours(Palette dashboard) {
        if (dashboard == lastIn) return lastOut;
        int[] base = dashboard.values(), out = new int[COLOURS.length];
        for (int i = 0; i < out.length; i++) {
            int src = colourSource[i];
            out[i] = src == CUSTOM_SOURCE ? custom[i] : src >= 0 ? base[src] : base[i];
        }
        lastIn = dashboard;
        lastOut = new Palette(out[0], out[1], out[2], out[3], out[4], out[5], out[6], out[7], out[8], out[9], out[10]);
        return lastOut;
    }

    /** The select options of a colour setting, as the manifest lists them. */
    static List<String> colourOptions() {
        List<String> out = new ArrayList<>();
        out.add(FROM_DASHBOARD);
        for (int r = 0; r < 8; r++) out.add(COLOURS[r][1]);
        out.add(CUSTOM);
        return out;
    }

    static SkinConfig from(Map<String, Object> settings) {
        return new SkinConfig(settings == null ? Collections.<String, Object>emptyMap() : settings);
    }

    private static Presets.Preset pick(Map<String, Presets.Preset> presets, Object name) {
        Presets.Preset p = name instanceof String ? presets.get(name) : null;
        return p != null ? p : presets.values().iterator().next();
    }

    private static String frame(Object name, String[] keys) {
        if (!(name instanceof String)) return null;
        for (String k : keys) if (Frames.NAMES.get(k).equals(name)) return k;
        return null;
    }

    private static Map<String, String> picks(Map<String, Object> settings, String prefix, String[][] slots) {
        Map<String, String> out = new HashMap<>();
        for (String[] slot : slots) {
            Object v = settings.get(prefix + slot[0]);
            if (!(v instanceof String)) continue;
            if (HIDDEN.equals(v) && HIDEABLE.contains(slot[0])) { out.put(slot[0], HIDDEN); continue; }
            for (Modules.Module m : Modules.KINDS.get(slot[1]).values()) if (m.title.equals(v)) out.put(slot[0], m.key);
        }
        return Collections.unmodifiableMap(out);
    }

    String frameKey(boolean dockedLook) {
        String over = dockedLook ? dockedFrame : fullFrame;
        return over != null ? over : (dockedLook ? docked : full).frame;
    }

    /** The module key for one slot of the frame drawn, or null to leave the slot empty. */
    String module(Frames.Frame f, String slot) {
        Frames.Slot sl = f.slots.get(slot);
        if (sl == null) return null;
        String setting = slot.equals(f.mainLevel) ? "level" : slot;
        String over = (f.docked ? dockedPicks : fullPicks).get(setting);
        if (HIDDEN.equals(over)) return sl.optional ? null : sl.def;
        if (over != null && Modules.find(sl.kind, over) != null) return over;
        Presets.Preset p = f.docked ? docked : full;
        String fromPreset = p.frame.equals(f.key) ? p.slots.get(slot) : null;
        return fromPreset != null && Modules.find(sl.kind, fromPreset) != null ? fromPreset : sl.def;
    }

    /** The select options for one slot setting, as the manifest lists them. */
    static List<String> options(String kind, boolean hideable) {
        List<String> out = new ArrayList<>();
        out.add(FROM_PRESET);
        if (hideable) out.add(HIDDEN);
        for (Modules.Module m : Modules.KINDS.get(kind).values()) out.add(m.title);
        return out;
    }
}
