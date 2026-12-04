// SPDX-License-Identifier: Apache-2.0
package ca.unimatrix01.lcards.voiceskin;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Settings, presets and frame layouts: everything the skin decides without drawing. */
public final class SkinConfigTest {
    static Map<String, Object> map(Object... pairs) {
        Map<String, Object> value = new HashMap<>();
        for (int i = 0; i < pairs.length; i += 2) value.put((String) pairs[i], pairs[i + 1]);
        return value;
    }

    static String module(SkinConfig c, boolean docked, String slot) {
        Frames.Frame f = Frames.create(c.frameKey(docked));
        f.layout(docked ? 760 : 1005, docked ? f.dockedHeight() : 600);
        return c.module(f, slot);
    }

    static List<String> manifestOptions(String manifest, String key) {
        Matcher m = Pattern.compile("\"key\":\\s*\"" + key + "\"[^\\]]*?\"options\":\\s*\\[([^\\]]*)\\]", Pattern.DOTALL).matcher(manifest);
        assert m.find() : "no options for " + key;
        List<String> out = new ArrayList<>();
        Matcher item = Pattern.compile("\"([^\"]*)\"").matcher(m.group(1));
        while (item.find()) out.add(item.group(1));
        return out;
    }

    public static void main(String[] args) throws Exception {
        // Defaults: the first preset of each look.
        SkinConfig c = SkinConfig.DEFAULT;
        assert c.frameKey(false).equals("deck") && c.frameKey(true).equals("header");
        assert module(c, false, "wave").equals("comb") && module(c, false, "state").equals("pair");
        assert c.decor && c.title.equals("VOICE INTERFACE");

        // A preset sets every slot of its frame.
        c = SkinConfig.from(map("full_preset", "Matrix scan"));
        assert c.frameKey(false).equals("scan");
        assert module(c, false, "scope").equals("matrix") && module(c, false, "band").equals("band") && module(c, false, "command").equals("pair");

        // An override changes one slot; "level" fills the frame's main level slot whatever it is called.
        c = SkinConfig.from(map("full_preset", "Comm wave", "full_custom", true, "full_level", "Helix", "full_state", "Phase blocks"));
        assert module(c, false, "wave").equals("helix") && module(c, false, "state").equals("blocks") && module(c, false, "answer").equals("fade");

        // Another frame than the preset's starts from that frame's own defaults.
        c = SkinConfig.from(map("full_preset", "Comm wave", "full_custom", true, "full_frame", "Briefing bracket"));
        assert c.frameKey(false).equals("bracket") && module(c, false, "level").equals("ladder") && module(c, false, "command").equals("bar");

        // Optional slots can be hidden; required ones can't.
        c = SkinConfig.from(map("full_tools", "Hidden", "full_preset", "Vital scan", "full_custom", true, "full_scope", "Hidden"));
        assert module(c, false, "scope") == null;
        c = SkinConfig.from(map("full_tools", "Hidden", "full_custom", true));
        assert module(c, false, "tools") == null;

        // Docked presets and overrides; unknown values fall back.
        c = SkinConfig.from(map("docked_preset", "Strip", "docked_custom", true, "docked_level", "Ladder", "full_preset", "Nonsense", "numbers", false, "title", "  bridge  "));
        assert c.frameKey(true).equals("strip") && module(c, true, "level").equals("ladder") && module(c, true, "state").equals("pair");
        assert c.frameKey(false).equals("deck") && !c.decor && c.title.equals("BRIDGE");

        // Every preset's modules exist and fit their slots' kinds.
        for (Map<String, Presets.Preset> group : Arrays.asList(Presets.FULL, Presets.DOCKED)) {
            for (Presets.Preset p : group.values()) {
                Frames.Frame f = Frames.create(p.frame);
                assert f != null : p.name;
                f.layout(1005, f.docked ? f.dockedHeight() : 600);
                for (Map.Entry<String, String> e : p.slots.entrySet()) {
                    Frames.Slot sl = f.slots.get(e.getKey());
                    assert sl != null : p.name + " has no slot " + e.getKey();
                    assert Modules.find(sl.kind, e.getValue()) != null : p.name + ": " + e.getValue() + " is not a " + sl.kind;
                }
            }
        }

        // Every frame lays out inside its box on every screen, with no empty slots.
        float[][] screens = {{1005, 600}, {600, 1005}, {1280, 800}, {960, 480}};
        for (String key : Frames.NAMES.keySet()) {
            Frames.Frame f = Frames.create(key);
            for (float[] sc : screens) {
                float w = f.docked ? Math.min(Frames.MAX_DOCKED, sc[0] - 48) : sc[0], h = f.docked ? f.dockedHeight() : sc[1];
                f.layout(w, h);
                assert f.slots.containsKey("answer") : key;
                for (Map.Entry<String, Frames.Slot> e : f.slots.entrySet()) {
                    Box b = e.getValue().box;
                    String at = key + " " + e.getKey() + " at " + sc[0] + "x" + sc[1];
                    assert b.w > 8 && b.h > 8 : at + " is empty";
                    assert b.x >= -0.01 && b.y >= -0.01 && b.x + b.w <= w + 0.01 && b.y + b.h <= h + 0.01 : at + " leaves the frame";
                }
            }
        }

        // The manifest offers exactly the names the code reads.
        String manifest = new String(Files.readAllBytes(Paths.get("kiosk-satellite-plugin.json")), StandardCharsets.UTF_8);
        // The preset pickers are filled by the plugin: every preset has its second line.
        for (String key : Arrays.asList("full_preset", "docked_preset")) {
            assert Pattern.compile("\"key\":\\s*\"" + key + "\"[^}]*\"choices\":\\s*\"plugin\"", Pattern.DOTALL).matcher(manifest).find() : key + " is a plugin choice";
        }
        for (Map<String, Presets.Preset> group : Arrays.asList(Presets.FULL, Presets.DOCKED)) {
            List<Map<String, Object>> choices = Presets.choices(group);
            assert choices.size() == group.size();
            for (Map<String, Object> ch : choices) assert !String.valueOf(ch.get("detail")).isEmpty() && group.containsKey(ch.get("id")) : ch;
        }
        // The per-part settings count only with "Change parts of the preset" on.
        c = SkinConfig.from(map("full_preset", "Comm wave", "full_level", "Helix", "full_frame", "Briefing bracket", "docked_level", "Ladder"));
        assert c.fullPicks.isEmpty() && c.dockedPicks.isEmpty() && c.fullFrame == null : "hidden settings never change the look";
        for (String slot : Arrays.asList("full_frame", "full_level", "full_scope", "full_state", "full_command", "full_answer", "full_tools")) {
            assert Pattern.compile("\"key\":\\s*\"" + slot + "\"[^}]*\"visibleWhen\":\\s*\\{\\s*\"key\":\\s*\"full_custom\"", Pattern.DOTALL).matcher(manifest).find() : slot;
        }
        List<String> fullFrames = new ArrayList<>(Collections.singletonList(SkinConfig.FROM_PRESET)), dockedFrames = new ArrayList<>(fullFrames);
        for (String k : Frames.FULL) fullFrames.add(Frames.NAMES.get(k));
        for (String k : Frames.DOCKED) dockedFrames.add(Frames.NAMES.get(k));
        assert manifestOptions(manifest, "full_frame").equals(fullFrames);
        assert manifestOptions(manifest, "docked_frame").equals(dockedFrames);
        for (String[] slot : SkinConfig.FULL_SLOTS)
            assert manifestOptions(manifest, "full_" + slot[0]).equals(SkinConfig.options(slot[1], SkinConfig.HIDEABLE.contains(slot[0]))) : "full_" + slot[0];
        for (String[] slot : SkinConfig.DOCKED_SLOTS)
            assert manifestOptions(manifest, "docked_" + slot[0]).equals(SkinConfig.options(slot[1], false)) : "docked_" + slot[0];
        // Colours: the manifest lists the code's options; dashboard names, Custom and bad values.
        for (String[] col : SkinConfig.COLOURS) {
            assert manifestOptions(manifest, col[0]).equals(SkinConfig.colourOptions()) : col[0];
            assert manifest.contains("\"key\": \"" + col[0] + "_custom\"") : col[0] + "_custom";
        }
        Palette dash = new Palette(1, 2, 3, 4, 5, 6, 7, 8);
        Palette same = SkinConfig.DEFAULT.colours(dash);
        assert java.util.Arrays.equals(same.values(), new int[] {1, 2, 3, 4, 5, 6, 7, 8, 5, 6, 4}) : "defaults follow the dashboard";
        Map<String, Object> cs = new HashMap<>();
        cs.put("color_speak", "Readings");
        cs.put("color_frame", "Custom");
        cs.put("color_frame_custom", "#123abc");
        cs.put("color_text", "Custom");
        cs.put("color_text_custom", "not a colour");
        cs.put("color_alert", "Nonsense");
        Palette got = SkinConfig.from(cs).colours(dash);
        assert got.speak == 5 : "speak takes the dashboard Readings";
        assert got.structure == 0xFF123ABC : "custom frame";
        assert got.text == 7 : "a bad custom colour keeps the dashboard's";
        assert got.alert == 8 : "an unknown name keeps the dashboard's";
        assert SkinConfig.parseColour("#fa0") == 0xFFFFAA00;
        System.out.println("SkinConfigTest passed");
    }
}
