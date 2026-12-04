// SPDX-License-Identifier: Apache-2.0
package ca.unimatrix01.lcards.voiceskin;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;

/** The Font setting: the LCARdS font list as choices, downloads into plugin storage, Antonio on any failure. */
public final class FontLinkTest {
    static final class Host extends SkinControllerTest.Host {
        final File data;
        List<Map<String, Object>> choices;
        final Map<String, List<Map<String, Object>>> allChoices = new HashMap<>();
        final List<String> results = new ArrayList<>();
        Host(File data) { this.data = data; }
        @Override public void setSettingChoices(String key, List<Map<String, Object>> list) { allChoices.put(key, list); if (FontLink.SETTING.equals(key)) choices = list; }
        @Override public boolean setupResult(String run, String state, String message) { results.add(run + " " + state + " " + message); return true; }
        @Override public String dataDirectory() { return data.getAbsolutePath(); }
    }

    /** The last sink call: [regular, medium, scale]. */
    static volatile Object[] applied;

    static Map<String, Object> map(Object... pairs) { return SkinControllerTest.map(pairs); }

    static Map<String, Object> font(String key, String name, String group, Object size, Object... faces) {
        return map("key", key, "name", name, "group", group, "size_adjust", size, "faces", Arrays.asList(faces));
    }

    static void await(java.util.function.BooleanSupplier done) throws InterruptedException {
        for (int i = 0; i < 200 && !done.getAsBoolean(); i++) Thread.sleep(10);
        assert done.getAsBoolean() : "timed out";
    }

    public static void main(String[] args) throws Exception {
        File data = Files.createTempDirectory("lcards-font-test").toFile();
        Host host = new Host(data);
        SkinState state = new SkinState();
        FontLink link = new FontLink(state);
        AtomicInteger downloads = new AtomicInteger();
        List<String> fetched = new ArrayList<>();
        link.fetcher = (url) -> {
            downloads.incrementAndGet();
            fetched.add(url);
            if (url.contains("huge")) return new java.io.InputStream() { long n; public int read() { return n++ < FontLink.MAX_BYTES + 10 ? 1 : -1; } };
            return new ByteArrayInputStream(("font " + url).getBytes());
        };
        link.loader = (file) -> file.getName();
        link.sink = (r, m, s) -> applied = new Object[] {r, m, s};

        // Not picked: no Home Assistant traffic. Picked: the list is asked for; Antonio comes
        // first in the choices, then each font in its group
        link.attach(host);
        link.configure("lcards_user_mono");
        assert host.fontCalls.isEmpty() && host.reads.isEmpty();
        link.setActive(true);
        assert host.fontCalls.size() == 1 && "lcards/fonts/native".equals(host.fontCalls.get(0).get("type"));
        Map<String, Object> mono = font("lcards_user_mono", "Mono", "My fonts", 110,
            map("url", "/lcards-user/fonts/Mono-R.ttf?m=1", "weight", 400, "style", "normal"),
            map("url", "/lcards-user/fonts/Mono-I.ttf?m=1", "weight", 400, "style", "italic"),
            map("url", "/lcards-user/fonts/Mono-B.ttf?m=1", "weight", 700, "style", "normal"));
        Map<String, Object> michroma = font("lcards_michroma", "Michroma", "Included", null,
            map("url", "/lcards/fonts/michroma-regular.ttf?v=1", "weight", 400, "style", "normal"));
        Map<String, Object> huge = font("lcards_user_huge", "Huge", "My fonts", null, map("url", "/lcards-user/fonts/huge.ttf?m=1", "weight", 400));
        host.fontResults.get(0).onResult(true, map("revision", 3, "fonts", Arrays.asList(mono, michroma, huge)), null);
        assert host.choices.size() == 4;
        assert "antonio".equals(host.choices.get(0).get("id")) && "Built in".equals(host.choices.get(0).get("group"));
        assert "lcards_user_mono".equals(host.choices.get(1).get("id")) && "My fonts".equals(host.choices.get(1).get("group")) && "Mono".equals(host.choices.get(1).get("label"));

        // Mono picked: Home Assistant's address, then the regular and bold files download into storage
        host.answer("getDashboardState", true, map("homeAssistantUrl", "http://ha.local:8123/"), null);
        await(() -> applied != null && applied[0] != null);
        assert ((String) applied[0]).startsWith("lcards_user_mono-") && ((String) applied[0]).endsWith(".ttf");
        assert !applied[0].equals(applied[1]) : "bold is its own file";
        assert ((Float) applied[2]) == 1.1f : "the size from the Fonts tab";
        assert fetched.equals(Arrays.asList("http://ha.local:8123/lcards-user/fonts/Mono-R.ttf?m=1", "http://ha.local:8123/lcards-user/fonts/Mono-B.ttf?m=1")) : fetched;
        File fonts = new File(data, "fonts");
        assert Objects.requireNonNull(fonts.list()).length == 2;

        // LCARdS says the fonts changed: the list is read again; files already there are not downloaded again
        link.onLcardsEvent(map("type", "event", "event", map("action", "fonts_changed", "revision", 4)));
        assert host.fontCalls.size() == 2;
        applied = null;
        host.fontResults.get(1).onResult(true, map("fonts", Arrays.asList(mono, michroma, huge)), null);
        host.answer("getDashboardState", true, map("homeAssistantUrl", "http://ha.local:8123"), null);
        await(() -> applied != null);
        assert downloads.get() == 2 : "kept from before";

        // Another font: its file downloads; the old ones are cleared from storage
        applied = null;
        link.configure("lcards_michroma");
        host.answer("getDashboardState", true, map("homeAssistantUrl", "http://ha.local:8123"), null);
        await(() -> applied != null && applied[0] != null);
        assert applied[0] == applied[1] : "one file: medium is the regular face";
        assert ((Float) applied[2]) == 1f;
        await(() -> Objects.requireNonNull(fonts.list()).length == 1);

        // Too big: Antonio, nothing left behind
        applied = null;
        link.configure("lcards_user_huge");
        host.answer("getDashboardState", true, map("homeAssistantUrl", "http://ha.local:8123"), null);
        await(() -> applied != null);
        assert applied[0] == null : "Antonio";
        assert Arrays.stream(Objects.requireNonNull(fonts.list())).noneMatch(n -> n.endsWith(".partial"));

        // An Error from Android loading the font (an OutOfMemoryError on a large file) is
        // caught on the font thread: Antonio, and the thread lives on for the next font
        FontLink.Loader real = link.loader;
        link.loader = (file) -> { throw new OutOfMemoryError("test: a huge font"); };
        applied = null;
        link.configure("lcards_michroma");
        host.answer("getDashboardState", true, map("homeAssistantUrl", "http://ha.local:8123"), null);
        await(() -> applied != null);
        assert applied[0] == null : "Antonio after an Error";
        link.loader = real;
        applied = null;
        link.configure("lcards_user_mono");
        host.answer("getDashboardState", true, map("homeAssistantUrl", "http://ha.local:8123"), null);
        await(() -> applied != null && applied[0] != null);

        // A font LCARdS no longer has, and Antonio picked: Antonio, without asking Home Assistant
        applied = null;
        link.configure("lcards_user_gone");
        assert applied != null && applied[0] == null;
        applied = null;
        link.configure("lcards_user_mono");
        host.answer("getDashboardState", true, map("homeAssistantUrl", "http://ha.local:8123"), null);
        await(() -> applied != null && applied[0] != null);
        applied = null;
        link.configure("antonio");
        assert applied != null && applied[0] == null && ((Float) applied[2]) == 1f;

        // Refresh in the settings: the run gets the outcome
        assert link.onEvent("settings.choices", map("key", "font", "run", "r1"));
        host.fontResults.get(host.fontResults.size() - 1).onResult(true, map("fonts", Arrays.asList(mono)), null);
        assert host.results.get(host.results.size() - 1).equals("r1 success Found 1 fonts.") : host.results;
        assert !link.onEvent("settings.choices", map("key", "other", "run", "r2"));
        // An older LCARdS without lcards/fonts/native
        link.onEvent("settings.choices", map("key", "font", "run", "r3"));
        host.fontResults.get(host.fontResults.size() - 1).onResult(false, null, "unknown_command: Unknown command.");
        assert host.results.get(host.results.size() - 1).equals("r3 error This needs LCARdS 2026.12 or later in Home Assistant.") : host.results;

        // The faces a font draws with: the normal face nearest 400, and for medium one of at least 500
        assert "/b".equals(FontLink.face(font("k", "K", "g", null, map("url", "/r", "weight", 400), map("url", "/b", "weight", 700)), 500, true).get("url"));
        assert "/r".equals(FontLink.face(font("k", "K", "g", null, map("url", "/i", "weight", 400, "style", "italic"), map("url", "/r", "weight", 300)), 400, false).get("url"));
        assert "/r".equals(FontLink.face(font("k", "K", "g", null, map("url", "/r", "weight", 400)), 500, true).get("url"));
        assert FontLink.localName("lcards_user_x", "/a/b.otf?m=3").matches("lcards_user_x-[0-9a-f]+\\.otf");
        assert !FontLink.localName("k", "/a.ttf?m=1").equals(FontLink.localName("k", "/a.ttf?m=2")) : "a replaced file downloads again";

        link.stop();

        // Through the controller: picking the skin reads the fonts; fonts_changed on the
        // palette link's lcards_event subscription reads them again; the palette still works
        Host h2 = new Host(data);
        SkinController skin = new SkinController();
        skin.configure(SkinConfig.from(map("font", "lcards_michroma")));
        skin.start(h2);
        assert h2.fontCalls.isEmpty();
        skin.onEvent("ks.voice.skin", map("selected", true));
        assert h2.fontCalls.size() == 1;
        skin.onEvent("ks.ha.subscription." + PaletteLink.KEY, map("type", "event", "event", map("action", "fonts_changed", "revision", 2)));
        assert h2.fontCalls.size() == 2;
        skin.onEvent("ks.ha.subscription." + PaletteLink.KEY, map("type", "event", "event", map("action", "palette_changed", "device_name", "x")));
        assert h2.fontCalls.size() == 2 : "only fonts_changed";
        skin.onEvent("ks.voice.skin", map("selected", false));
        skin.onEvent("ks.ha.subscription." + PaletteLink.KEY, map("type", "event", "event", map("action", "fonts_changed", "revision", 3)));
        assert h2.fontCalls.size() == 2 : "not picked: no traffic";
        skin.stop();

        // The settings page: the preset pickers' choices, and Preview playing a sample turn
        Host h3 = new Host(data);
        SkinController.previewMs = 600;
        SkinController sk = new SkinController();
        sk.configure(SkinConfig.from(map("docked_preset", "Strip")));
        sk.start(h3);
        assert h3.allChoices.get("full_preset").size() == Presets.FULL.size();
        assert "Picard".equals(h3.allChoices.get("full_preset").get(0).get("group")) && !String.valueOf(h3.allChoices.get("docked_preset").get(0).get("detail")).isEmpty();
        Palette dashboard = new Palette(0xFF112233, 0xFF223344, 0xFF334455, 0xFF445566, 0xFF556677, 0xFF667788, 0xFF778899, 0xFF8899AA);
        sk.state.palette = dashboard;
        sk.state.textScale = 1.25f;
        Runnable listener = () -> {};
        sk.state.listener = listener;
        sk.onEvent("settings.button", map("id", "previewDocked", "run", "p1"));
        assert h3.overlays.containsKey(SkinController.KEY) && "docked".equals(sk.drawn());
        assert h3.results.get(h3.results.size() - 1).startsWith("p1 running");
        assert h3.fontCalls.size() == 1 : "the chosen font is loaded for the preview";
        await(() -> "processing".equals(sk.state.voiceState));
        assert SkinController.PREVIEW_COMMAND.equals(sk.state.command);
        await(() -> "responding".equals(sk.state.voiceState) && !sk.state.answer.isEmpty());
        await(() -> !h3.overlays.containsKey(SkinController.KEY));
        assert sk.drawn() == null && sk.state.command.isEmpty() : "back to idle";
        // the dashboard's palette, the appearance and the redraw listener survive a preview
        assert sk.state.palette == dashboard && sk.state.textScale == 1.25f && sk.state.listener == listener : "a preview keeps the palette (2026-12-03: it reset to the defaults)";
        assert h3.results.get(h3.results.size() - 1).equals("p1 success Done.") : h3.results;
        // a real conversation takes over a preview
        sk.onEvent("settings.button", map("id", "previewFull", "run", "p2"));
        assert "full".equals(sk.drawn());
        sk.onEvent("ks.voice.overlay", map("overlay", "full"));
        assert h3.results.get(h3.results.size() - 1).startsWith("p2 success A conversation started");
        // Cancel stops it
        sk.onEvent("ks.voice.overlay", map("overlay", "hidden"));
        sk.onEvent("settings.button", map("id", "previewFull", "run", "p3"));
        sk.onEvent("settings.cancel", map("run", "p3", "reason", "canceled"));
        assert sk.drawn() == null && !h3.overlays.containsKey(SkinController.KEY);
        // Refresh on a preset picker publishes them again
        h3.allChoices.clear();
        sk.onEvent("settings.choices", map("key", "docked_preset", "run", "c1"));
        assert h3.allChoices.containsKey("docked_preset") && h3.results.get(h3.results.size() - 1).equals("c1 success 4 presets.");
        sk.stop();
        System.out.println("font passed");
    }
}
