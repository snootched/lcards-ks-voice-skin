// SPDX-License-Identifier: Apache-2.0
// Follows the pattern of VoiceSkinDemo and OverlayDemo in jxlarrea/kiosk-satellite-plugins (Apache-2.0);
// the overlay transition helper animated() follows Hovi by Ponderosa (dlarkinsponderosa/hovi-voice-skin, Apache-2.0).
package ca.unimatrix01.lcards.voiceskin;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import me.jxl.kiosk.plugins.OverlaySpec;
import me.jxl.kiosk.plugins.PluginHost;

/**
 * Decides when the skin draws and in which look, and keeps the turn's state
 * (voice state, level, text, appearance) for the view. Only voice.skin is
 * followed until this skin is picked; the turn's events are followed while it
 * is, so the plugin costs nothing while another skin draws the turn.
 *
 * Plugin worker thread in, main thread out: everything the view reads is in
 * {@link SkinState} (volatile fields).
 */
final class SkinController {
    static final String KEY = "voice_skin";
    /** Where the docked bar sits above the bottom edge, in dp. */
    static final int DOCK_INSET = 24;
    /** The turn's events, followed only while the skin is picked. */
    static final String[] EVENTS = {"voice.overlay", "voice.state", "voice.level", "voice.text", "voice.appearance"};

    final SkinState state = new SkinState();
    final PaletteLink palette = new PaletteLink(state);
    final SpeakerLink speaker = new SpeakerLink(state);
    final FontLink font = new FontLink(state);
    private PluginHost host;
    private int generation;
    private boolean selected;
    /** A voice.skin event arrived, which is newer than the first read. */
    private boolean skinHeard;
    private boolean stateHeard;
    private boolean appearanceHeard;
    private String overlay = "hidden";
    /** What it draws: null, "full" or "docked". */
    private String drawn;
    private boolean following;
    /** The Preview buttons: the look playing ("full", "docked") or null, its run and start. */
    private String preview;
    private String previewRun;
    private long previewAt;
    private String previewPhase;
    private ScheduledExecutorService ticker;
    private ScheduledFuture<?> previewTick;
    /** How long a preview plays, and its sample conversation. */
    static long previewMs = 10_000; // shorter in the tests
    static final String PREVIEW_COMMAND = "What is the warp core status?";
    static final String PREVIEW_ANSWER = "Warp core output is steady at 98 percent. All decks report ready, and the next diagnostic runs at 0900 hours.";

    synchronized void start(PluginHost host) {
        this.host = host;
        state.log = host::log;
        palette.attach(host);
        speaker.attach(host);
        font.attach(host);
        publishPresets();
        int current = ++generation;
        try {
            host.subscribe("voice.skin");
        } catch (IllegalArgumentException | UnsupportedOperationException olderHost) {
            return;
        }
        try {
            host.executeCommand("getVoiceState", Collections.<String, Object>emptyMap(), (ok, data, error) -> {
                synchronized (SkinController.this) {
                    if (current != generation || !ok || !(data instanceof Map)) return;
                    Map<?, ?> read = (Map<?, ?>) data;
                    if (!skinHeard) selected = Boolean.TRUE.equals(read.get("skinSelected"));
                    if ("hidden".equals(overlay) && read.get("overlay") instanceof String) overlay = (String) read.get("overlay");
                    if (!stateHeard && read.get("state") instanceof String) state.voiceState = (String) read.get("state");
                    follow();
                    update();
                }
            });
        } catch (UnsupportedOperationException olderHost) {
            // The voice.skin event alone still brings the skin up.
        }
    }

    private void follow() {
        if (host == null || selected == following) return;
        following = selected;
        palette.setActive(following);
        speaker.setActive(following);
        font.setActive(following);
        int current = generation;
        for (String event : EVENTS) {
            try {
                if (following) host.subscribe(event);
                else host.unsubscribe(event);
            } catch (IllegalArgumentException olderHost) {
                // An event this Kiosk Satellite does not have.
            }
        }
        if (!following) return;
        try {
            host.executeCommand("getVoiceAppearance", Collections.<String, Object>emptyMap(), (ok, data, error) -> {
                synchronized (SkinController.this) {
                    if (current == generation && ok && data instanceof Map && !appearanceHeard) appearance((Map<?, ?>) data);
                }
            });
            host.executeCommand("getVoiceText", Collections.<String, Object>emptyMap(), (ok, data, error) -> {
                synchronized (SkinController.this) {
                    if (current == generation && ok && data instanceof Map && state.command.isEmpty() && state.answer.isEmpty()) words((Map<?, ?>) data);
                }
            });
        } catch (UnsupportedOperationException olderHost) {
            // Events alone still bring the skin up.
        }
    }

    synchronized void onEvent(String event, Map<String, Object> payload) {
        if (host == null) return;
        // fonts_changed arrives on the palette link's lcards_event subscription
        if (("ks.ha.subscription." + PaletteLink.KEY).equals(event)) font.onLcardsEvent(payload);
        if (palette.onEvent(event, payload) || speaker.onEvent(event, payload) || font.onEvent(event, payload)) return;
        if (settingsEvent(event, payload)) return;
        // A real conversation takes the screen from a preview
        if (preview != null && "ks.voice.overlay".equals(event) && !"hidden".equals(payload.get("overlay"))) endPreview("A conversation started, so the preview stopped.", "success");
        switch (event) {
            case "ks.voice.skin":
                selected = Boolean.TRUE.equals(payload.get("selected"));
                skinHeard = true;
                follow();
                break;
            case "ks.voice.overlay":
                overlay = String.valueOf(payload.get("overlay"));
                break;
            case "ks.voice.state":
                stateHeard = true;
                state.voiceState = payload.get("state") instanceof String ? (String) payload.get("state") : "idle";
                speaker.onVoiceState(state.voiceState);
                return;
            case "ks.voice.level":
                Object value = payload.get("level");
                state.level = value instanceof Number ? ((Number) value).floatValue() : 0;
                return;
            case "ks.voice.text":
                words(payload);
                return;
            case "ks.voice.appearance":
                appearanceHeard = true;
                appearance(payload);
                return;
            default:
                return;
        }
        update();
    }

    synchronized String drawn() { return drawn; }

    /** New settings: the view picks them up on its next frame. */
    void configure(SkinConfig config) {
        state.config = config;
        palette.configure(config.lcardsDevice);
        speaker.configure(config.speakerShow, config.speakerSensor);
        font.configure(config.font);
        state.changed();
    }

    private void appearance(Map<?, ?> settings) {
        state.theme = settings.get("theme") instanceof String ? (String) settings.get("theme") : "auto";
        state.background = settings.get("background") instanceof Number ? ((Number) settings.get("background")).floatValue() : null;
        state.textScale = settings.get("textScale") instanceof Number ? ((Number) settings.get("textScale")).floatValue() : 1;
        state.reactive = !Boolean.FALSE.equals(settings.get("reactive"));
        state.changed();
    }

    private void words(Map<?, ?> text) {
        state.command = text.get("command") instanceof String ? (String) text.get("command") : "";
        state.answer = text.get("answer") instanceof String ? (String) text.get("answer") : "";
        Object tools = text.get("tools");
        List<String> lines = new ArrayList<>();
        if (tools instanceof List) for (Object tool : (List<?>) tools) if (tool != null) lines.add(String.valueOf(tool));
        state.tools = Collections.unmodifiableList(lines);
        state.announcement = Boolean.TRUE.equals(text.get("announcement"));
        state.streaming = text.get("streaming") instanceof Boolean ? (Boolean) text.get("streaming") : null;
        speaker.onVoiceText(text);
        state.changed();
    }

    // ---------- the settings page: preset pickers and Preview ----------

    /** The preset pickers' choices, with a second line each. Local: no Home Assistant traffic. */
    private void publishPresets() {
        try {
            host.setSettingChoices("full_preset", Presets.choices(Presets.FULL));
            host.setSettingChoices("docked_preset", Presets.choices(Presets.DOCKED));
        } catch (UnsupportedOperationException olderHost) {
            // Older Kiosk Satellite: the setting shows the saved name as text.
        }
    }

    /** Preview buttons, Refresh on a preset picker, Cancel on a preview. */
    private boolean settingsEvent(String event, Map<String, Object> payload) {
        Object run = payload.get("run");
        String r = run instanceof String ? (String) run : null;
        if ("settings.button".equals(event)) {
            Object id = payload.get("id");
            if ("previewFull".equals(id) || "previewDocked".equals(id)) {
                startPreview("previewFull".equals(id) ? "full" : "docked", r);
                return true;
            }
        } else if ("settings.choices".equals(event)) {
            Object key = payload.get("key");
            if ("full_preset".equals(key) || "docked_preset".equals(key)) {
                publishPresets();
                report(r, "success", ("full_preset".equals(key) ? Presets.FULL : Presets.DOCKED).size() + " presets.");
                return true;
            }
        } else if ("settings.cancel".equals(event) && preview != null && r != null && r.equals(previewRun)) {
            previewRun = null;
            endPreview(null, null);
            return true;
        }
        return false;
    }

    private void report(String run, String result, String message) {
        if (run == null || host == null) return;
        try {
            host.setupResult(run, result, message);
        } catch (UnsupportedOperationException olderHost) {
            // No runs on this Kiosk Satellite.
        }
    }

    /** Play a sample conversation in one look with the current settings, about 10 seconds. */
    private void startPreview(String look, String run) {
        if (preview == null && drawn != null) {
            report(run, "error", "A conversation is on screen. Try again when it ends.");
            return;
        }
        if (preview != null) endPreview(null, null);
        preview = look;
        previewRun = run;
        previewAt = System.currentTimeMillis();
        previewPhase = null;
        // the dashboard's colours and the chosen font, even while another skin is picked
        // (the person pressed Preview, so Home Assistant traffic is expected)
        if (!following) {
            palette.setActive(true);
            font.setActive(true);
        }
        state.clearTurn();
        show(look);
        report(run, "running", "Playing the " + ("full".equals(look) ? "full screen" : "docked") + " look on this kiosk.");
        if (ticker == null) {
            ticker = Executors.newSingleThreadScheduledExecutor((Runnable rr) -> {
                Thread t = new Thread(rr, "lcards-skin-preview");
                t.setDaemon(true);
                return t;
            });
        }
        int current = generation;
        previewTick = ticker.scheduleAtFixedRate(() -> {
            synchronized (SkinController.this) {
                if (current == generation) previewStep();
            }
        }, 0, 33, TimeUnit.MILLISECONDS);
    }

    /** One frame of the preview: listening, processing, then the answer, with a moving level. */
    private void previewStep() {
        if (preview == null) return;
        long t = System.currentTimeMillis() - previewAt;
        String phase = t < previewMs / 4 ? "listening" : t < previewMs * 45 / 100 ? "processing" : t < previewMs ? "responding" : null;
        if (phase == null) {
            endPreview("", "success"); // no message: a finished preview leaves nothing under the button
            return;
        }
        double wave = Math.abs(Math.sin(t / 110.0)) * (0.55 + 0.45 * Math.abs(Math.sin(t / 470.0)));
        state.level = "processing".equals(phase) ? 0 : (float) (0.15 + 0.75 * wave);
        if (phase.equals(previewPhase)) return;
        previewPhase = phase;
        state.voiceState = phase;
        if (!"listening".equals(phase)) state.command = PREVIEW_COMMAND;
        if ("responding".equals(phase)) state.answer = PREVIEW_ANSWER;
        state.changed();
    }

    /** End the preview: back to what a real conversation would show (usually nothing). */
    private void endPreview(String message, String result) {
        if (previewTick != null) previewTick.cancel(false);
        previewTick = null;
        String run = previewRun;
        preview = previewRun = previewPhase = null;
        if (!following) {
            palette.setActive(false);
            font.setActive(false);
        }
        // only the sample conversation goes: the palette, appearance and listener stay
        state.clearTurn();
        state.changed();
        drawn = null;
        if (host != null) host.hideOverlay(KEY);
        report(run, result, message);
        if (host != null) update();
    }

    private void show(String look) {
        drawn = look;
        if ("full".equals(look)) {
            host.showOverlay(KEY, animated(OverlaySpec.fullScreen().onTop(true).touchable(false).closeOnBack(false), OverlaySpec.FADE, 300), new SkinFactory(state, false));
        } else {
            host.showOverlay(KEY, animated(OverlaySpec.at(OverlaySpec.BOTTOM).inset(DOCK_INSET).onTop(true).touchable(false).closeOnBack(false), OverlaySpec.SLIDE, 250), new SkinFactory(state, true));
        }
    }

    /** Shows the skin while it is picked and the overlay is up, in the look that matches it. */
    private void update() {
        if (preview != null) return; // the preview has the screen until it ends
        String want = selected && ("full".equals(overlay) || "docked".equals(overlay)) ? overlay : null;
        if (want == null ? drawn == null : want.equals(drawn)) return;
        drawn = want;
        if (want == null) {
            host.hideOverlay(KEY);
            state.level = 0;
        } else {
            show(want);
        }
    }

    private static OverlaySpec animated(OverlaySpec spec, String transition, int ms) {
        try {
            return spec.enter(transition).exit(transition).transitionDuration(ms);
        } catch (LinkageError olderHost) {
            return spec;
        }
    }

    /** No host calls here: the host is revoked before stop(). */
    synchronized void stop() {
        palette.stop();
        speaker.stop();
        font.stop();
        if (previewTick != null) previewTick.cancel(false);
        if (ticker != null) ticker.shutdownNow();
        ticker = null;
        previewTick = null;
        preview = previewRun = previewPhase = null;
        host = null;
        generation++;
        selected = skinHeard = stateHeard = appearanceHeard = following = false;
        overlay = "hidden";
        drawn = null;
        state.reset();
    }
}
