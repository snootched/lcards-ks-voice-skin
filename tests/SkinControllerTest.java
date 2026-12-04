// SPDX-License-Identifier: Apache-2.0
// Follows VoiceSkinDemoTest in jxlarrea/kiosk-satellite-plugins (Apache-2.0).
package ca.unimatrix01.lcards.voiceskin;

import java.util.*;
import me.jxl.kiosk.plugins.OverlayFactory;
import me.jxl.kiosk.plugins.OverlaySpec;
import me.jxl.kiosk.plugins.PluginHost;

public final class SkinControllerTest {
    static class Host implements PluginHost {
        final Set<String> subscriptions = new HashSet<>();
        final Map<String, CommandCallback> reads = new HashMap<>();
        final Map<String, OverlaySpec> overlays = new HashMap<>();
        int shows;
        final Map<String, Integer> commandCount = new HashMap<>();
        final Map<String, List<CommandCallback>> pending = new HashMap<>();
        public synchronized void executeCommand(String command, Map<String, Object> arguments, CommandCallback callback) { reads.put(command, callback); commandCount.merge(command, 1, Integer::sum); pending.computeIfAbsent(command, k -> new ArrayList<>()).add(callback); }
        /** Answers every read of this command still waiting. */
        synchronized void answer(String command, boolean ok, Object data, String error) {
            List<CommandCallback> waiting = pending.remove(command);
            if (waiting != null) for (CommandCallback cb : waiting) cb.onResult(ok, data, error);
        }
        public void subscribe(String event) { subscriptions.add(event); }
        public void unsubscribe(String event) { subscriptions.remove(event); }
        public void showOverlay(String key, OverlaySpec spec, OverlayFactory factory) { assert key.matches("[a-z][a-z0-9_]{0,39}") : key; overlays.put(key, spec); shows++; }
        public void hideOverlay(String key) { overlays.remove(key); }
        public void showWindow(String title, String message, String button) {}
        public void hideWindow() {}
        public void log(String message) {}
        public void status(String message, boolean error) {}
        final List<Map<String, Object>> haCalls = new ArrayList<>();
        final List<CommandCallback> haResults = new ArrayList<>();
        final Map<String, Map<String, Object>> haSubs = new HashMap<>();
        final List<CommandCallback> subResults = new ArrayList<>();
        /** lcards/fonts/* calls (the Font setting, FontLinkTest), kept apart from the palette's. */
        final List<Map<String, Object>> fontCalls = new ArrayList<>();
        final List<CommandCallback> fontResults = new ArrayList<>();
        public synchronized void haCall(Map<String, Object> message, CommandCallback callback) {
            if (String.valueOf(message.get("type")).startsWith("lcards/fonts/")) { fontCalls.add(message); fontResults.add(callback); return; }
            haCalls.add(message); haResults.add(callback);
        }
        public synchronized void haSubscribe(String key, Map<String, Object> message, CommandCallback callback) { haSubs.put(key, message); subResults.add(callback); }
        public void haUnsubscribe(String key) { haSubs.remove(key); }
    }

    static Map<String, Object> map(Object... pairs) {
        Map<String, Object> value = new HashMap<>();
        for (int i = 0; i < pairs.length; i += 2) value.put((String) pairs[i], pairs[i + 1]);
        return value;
    }

    public static void main(String[] args) {
        Host host = new Host();
        SkinController skin = new SkinController();
        skin.start(host);
        // Not picked: only the skin choice is followed.
        assert host.subscriptions.equals(Collections.singleton("voice.skin")) : host.subscriptions;
        host.reads.get("getVoiceState").onResult(true, map("skinSelected", false, "overlay", "hidden", "state", "idle"), null);
        skin.onEvent("ks.voice.overlay", map("overlay", "full"));
        assert host.overlays.isEmpty() && skin.drawn() == null;

        // Picked: it follows the turn, including voice.state, and draws full screen on top, passing touches through.
        skin.onEvent("ks.voice.skin", map("selected", true));
        assert host.subscriptions.containsAll(Arrays.asList(SkinController.EVENTS)) : host.subscriptions;
        OverlaySpec full = host.overlays.get(SkinController.KEY);
        assert full != null && full.onTop() && !full.touchable();
        skin.onEvent("ks.voice.state", map("state", "listening"));
        skin.onEvent("ks.voice.level", map("level", 0.6));
        assert "listening".equals(skin.state.voiceState) && skin.state.level == 0.6f;
        // A state or level change never rebuilds the overlay.
        assert host.shows == 1;

        // Text arrives; the view is told.
        int[] told = {0};
        skin.state.listener = () -> told[0]++;
        skin.onEvent("ks.voice.text", map("command", "turn on the lights", "answer", "", "tools", Collections.emptyList()));
        skin.onEvent("ks.voice.text", map("command", "turn on the lights", "answer", "Done.", "tools", Collections.singletonList("Turned on Kitchen"), "announcement", false));
        assert told[0] == 2 && "Done.".equals(skin.state.answer) && skin.state.tools.equals(Collections.singletonList("Turned on Kitchen"));

        // Docked replaces the full look; hidden removes it and the level drops.
        skin.onEvent("ks.voice.overlay", map("overlay", "docked"));
        OverlaySpec docked = host.overlays.get(SkinController.KEY);
        assert docked != null && docked != full && "docked".equals(skin.drawn());
        skin.onEvent("ks.voice.overlay", map("overlay", "hidden"));
        assert host.overlays.isEmpty() && skin.state.level == 0;

        // Appearance settings are kept for the view.
        skin.onEvent("ks.voice.appearance", map("theme", "dark", "background", 0.4, "textScale", 1.5, "reactive", false));
        assert skin.state.background == 0.4f && skin.state.textScale == 1.5f && !skin.state.reactive;

        // Another skin picked mid turn: it steps aside and stops following the turn.
        skin.onEvent("ks.voice.overlay", map("overlay", "full"));
        skin.onEvent("ks.voice.skin", map("selected", false));
        assert host.overlays.isEmpty();
        assert host.subscriptions.equals(Collections.singleton("voice.skin")) : host.subscriptions;

        // Stop: no host calls, state reset; a late callback from before stop is ignored.
        PluginHost.CommandCallback late = host.reads.get("getVoiceState");
        skin.stop();
        late.onResult(true, map("skinSelected", true, "overlay", "full"), null);
        assert skin.drawn() == null && "idle".equals(skin.state.voiceState);
        palette();
        retries();
        speaker();
        System.out.println("SkinControllerTest passed");
    }

    static Map<String, Object> paletteResult(String structure) {
        return map("device_name", "Kitchen", "palette", map("colors", map("structure", structure, "text", "#ffffff", "bogus", "#000000"), "alert_mode", "red_alert"));
    }

    /** The LCARdS palette: read by name while picked, again on palette_changed for that name. */
    static void palette() {
        Host host = new Host();
        SkinController skin = new SkinController();
        skin.configure(SkinConfig.from(map()));
        skin.start(host);
        // Not picked: no Home Assistant traffic.
        assert host.haSubs.isEmpty() && host.haCalls.isEmpty();
        skin.onEvent("ks.voice.skin", map("selected", true));
        assert "lcards/subscribe".equals(host.haSubs.get(PaletteLink.KEY).get("type"));
        // No name set: the kiosk's own name is asked for, then the palette read by it.
        host.answer("getDeviceInfo", true, map("name", "Kitchen"), null);
        assert host.haCalls.size() == 1 && "lcards/palette/get".equals(host.haCalls.get(0).get("type")) && "Kitchen".equals(host.haCalls.get(0).get("device_name"));
        int[] told = {0};
        skin.state.listener = () -> told[0]++;
        host.haResults.get(0).onResult(true, paletteResult("#112233"), null);
        assert skin.state.palette.structure == 0xFF112233 && skin.state.palette.text == 0xFFFFFFFF && told[0] == 1;
        assert skin.state.palette.dark == Palette.DEFAULT.dark; // missing roles keep the defaults

        // palette_changed for another device is ignored; for this one (any case) it reads again.
        skin.onEvent("ks.ha.subscription.lcards", map("type", "event", "event", map("action", "palette_changed", "device_name", "Hall")));
        skin.onEvent("ks.ha.subscription.lcards", map("type", "event", "event", map("action", "reload")));
        assert host.haCalls.size() == 1;
        skin.onEvent("ks.ha.subscription.lcards", map("type", "event", "event", map("action", "palette_changed", "device_name", " kitchen ")));
        assert host.haCalls.size() == 2;
        host.haResults.get(1).onResult(true, paletteResult("#445566"), null);
        assert skin.state.palette.structure == 0xFF445566;

        // After a reconnect it reads again; a refused subscription is opened again.
        skin.onEvent("ks.ha.subscription.lcards", map("type", "resubscribed"));
        assert host.haCalls.size() == 3;
        host.haSubs.clear();
        skin.onEvent("ks.ha.subscription.lcards", map("type", "ended", "error", map("code", "x")));
        assert host.haSubs.containsKey(PaletteLink.KEY) && host.haCalls.size() == 4;

        // The setting names the device: read by that name; no palette or an error falls back to the defaults.
        skin.configure(SkinConfig.from(map("lcards_device", " Bridge ")));
        assert "Bridge".equals(host.haCalls.get(4).get("device_name"));
        host.haResults.get(3).onResult(true, paletteResult("#999999"), null); // a late answer for the old name
        assert skin.state.palette.structure == 0xFF445566;
        host.haResults.get(4).onResult(true, map("device_name", "Bridge", "palette", null), null);
        assert skin.state.palette.equals(Palette.DEFAULT);

        // Another skin picked: the subscription ends.
        skin.onEvent("ks.voice.skin", map("selected", false));
        assert host.haSubs.isEmpty();
        assert PaletteLink.hex("#00ff7f") == 0xFF00FF7F && PaletteLink.hex("red") == null && PaletteLink.hex("#12345") == null;
    }

    static void sleep(long ms) {
        try { Thread.sleep(ms); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
    }

    /** Started while Home Assistant is out of reach: everything that failed is tried again; a failed read keeps the colours. */
    static void retries() {
        long[] saved = PaletteLink.RETRY_MS;
        PaletteLink.RETRY_MS = new long[] {30};
        try {
            Host host = new Host();
            SkinController skin = new SkinController();
            skin.configure(SkinConfig.from(map("speaker_show", false)));
            skin.start(host);
            skin.onEvent("ks.voice.skin", map("selected", true));
            // The subscription and the kiosk name both fail.
            synchronized (host) {
                assert host.subResults.size() == 1 && host.commandCount.get("getDeviceInfo") == 1;
                host.subResults.get(0).onResult(false, null, "not connected");
                host.answer("getDeviceInfo", false, null, "not connected");
            }
            sleep(200);
            synchronized (host) {
                assert host.subResults.size() == 2 : "subscription tried again";
                assert host.commandCount.get("getDeviceInfo") == 2 : "name asked again";
                host.answer("getDeviceInfo", true, map("name", "Kitchen"), null);
                assert host.haCalls.size() == 1;
                host.haResults.get(0).onResult(true, paletteResult("#112233"), null);
            }
            assert skin.state.palette.structure == 0xFF112233;
            // Home Assistant drops: a failed read keeps the colours and is tried again.
            skin.onEvent("ks.ha.subscription.lcards", map("type", "resubscribed"));
            synchronized (host) {
                assert host.haCalls.size() == 2;
                host.haResults.get(1).onResult(false, null, "timeout");
            }
            assert skin.state.palette.structure == 0xFF112233 : "colours kept";
            sleep(200);
            synchronized (host) {
                assert host.haCalls.size() == 3 : "read tried again";
                host.haResults.get(2).onResult(true, paletteResult("#445566"), null);
            }
            assert skin.state.palette.structure == 0xFF445566;
            // No stored palette is an answer, not a failure: defaults, no retry.
            skin.onEvent("ks.ha.subscription.lcards", map("type", "resubscribed"));
            synchronized (host) { host.haResults.get(3).onResult(true, map("device_name", "Kitchen", "palette", null), null); }
            sleep(150);
            assert host.haCalls.size() == 4 && skin.state.palette.equals(Palette.DEFAULT);
            // A pending retry dies with the plugin.
            skin.onEvent("ks.ha.subscription.lcards", map("type", "resubscribed"));
            synchronized (host) { host.haResults.get(4).onResult(false, null, "timeout"); }
            skin.stop();
            sleep(150);
            assert host.haCalls.size() == 5 : "no retry after stop";
        } finally {
            PaletteLink.RETRY_MS = saved;
        }
    }

    static Map<String, Object> sensor(String state, Object color) {
        return map("entityId", "sensor.tab_a9_speaker", "status", "available", "state", state, "attributes", color == null ? map() : map("color", color));
    }

    /** Who is talking: the Speaker sensor during a turn, cleared at the next turn; voice.text wins; settings. */
    static void speaker() {
        Host host = new Host();
        SkinController skin = new SkinController();
        skin.configure(SkinConfig.from(map()));
        skin.start(host);
        skin.onEvent("ks.voice.skin", map("selected", true));
        host.answer("getDeviceInfo", true, map("name", "Tab A9+"), null);
        String feed = "ha.entity.sensor.tab_a9_speaker", event = "ks." + feed;
        assert host.subscriptions.contains(feed) : "sensor followed by the kiosk's name";
        // The sensor's old value while idle is not this turn's speaker.
        skin.onEvent(event, sensor("Leo", null));
        assert skin.state.speaker.isEmpty();
        // A turn: emptied when the command starts, then named, with Ground Control's colour.
        skin.onEvent("ks.voice.state", map("state", "listening"));
        skin.onEvent(event, sensor("", null));
        skin.onEvent(event, sensor("Ana", "#e8a33d"));
        assert "Ana".equals(skin.state.speaker) && skin.state.speakerColor == 0xFFE8A33D;
        skin.onEvent("ks.voice.state", map("state", "processing"));
        assert "Ana".equals(skin.state.speaker) : "kept through the turn";
        // The next turn starts with nobody named; no colour means the Speaker colour role.
        skin.onEvent("ks.voice.state", map("state", "listening"));
        assert skin.state.speaker.isEmpty();
        skin.onEvent(event, sensor("Leo", null));
        assert "Leo".equals(skin.state.speaker) && skin.state.speakerColor == null;
        // A speaker in voice.text (a future Kiosk Satellite) wins over the sensor.
        skin.onEvent("ks.voice.text", map("command", "Lights on", "answer", "", "speaker", map("name", "Mia", "color", "#3366ff")));
        skin.onEvent(event, sensor("Leo", null));
        assert "Mia".equals(skin.state.speaker) && skin.state.speakerColor == 0xFF3366FF;
        // A sensor set by hand is followed instead; one that isn't a sensor is refused.
        skin.configure(SkinConfig.from(map("speaker_sensor", "sensor.kitchen_speaker")));
        assert !host.subscriptions.contains(feed) && host.subscriptions.contains("ha.entity.sensor.kitchen_speaker");
        skin.configure(SkinConfig.from(map("speaker_sensor", "light.kitchen")));
        assert !host.subscriptions.contains("ha.entity.sensor.kitchen_speaker") && !host.subscriptions.contains("ha.entity.light.kitchen");
        // Show who is talking off: nothing followed, nothing shown.
        skin.configure(SkinConfig.from(map("speaker_show", false)));
        assert skin.state.speaker.isEmpty() && host.subscriptions.stream().noneMatch(e -> e.startsWith("ha.entity."));
        assert SpeakerLink.sensorFor("TabA9Plus").equals("sensor.taba9plus_speaker") && SpeakerLink.sensorFor("  ") == null;
        // Another skin picked: the sensor is let go.
        skin.configure(SkinConfig.from(map()));
        host.answer("getDeviceInfo", true, map("name", "Tab A9+"), null);
        assert host.subscriptions.contains(feed);
        skin.onEvent("ks.voice.skin", map("selected", false));
        assert !host.subscriptions.contains(feed);
        System.out.println("speaker passed");
    }
}
