// SPDX-License-Identifier: Apache-2.0
// Follows the pattern of VoiceSkinDemo and OverlayDemo in jxlarrea/kiosk-satellite-plugins (Apache-2.0);
// the overlay transition helper animated() follows Hovi by Ponderosa (dlarkinsponderosa/hovi-voice-skin, Apache-2.0).
package ca.unimatrix01.lcards.voiceskin;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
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

    synchronized void start(PluginHost host) {
        this.host = host;
        state.log = host::log;
        palette.attach(host);
        speaker.attach(host);
        font.attach(host);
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

    /** Shows the skin while it is picked and the overlay is up, in the look that matches it. */
    private void update() {
        String want = selected && ("full".equals(overlay) || "docked".equals(overlay)) ? overlay : null;
        if (want == null ? drawn == null : want.equals(drawn)) return;
        drawn = want;
        if (want == null) {
            host.hideOverlay(KEY);
            state.level = 0;
        } else if ("full".equals(want)) {
            host.showOverlay(KEY, animated(OverlaySpec.fullScreen().onTop(true).touchable(false).closeOnBack(false), OverlaySpec.FADE, 300), new SkinFactory(state, false));
        } else {
            host.showOverlay(KEY, animated(OverlaySpec.at(OverlaySpec.BOTTOM).inset(DOCK_INSET).onTop(true).touchable(false).closeOnBack(false), OverlaySpec.SLIDE, 250), new SkinFactory(state, true));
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
        host = null;
        generation++;
        selected = skinHeard = stateHeard = appearanceHeard = following = false;
        overlay = "hidden";
        drawn = null;
        state.reset();
    }
}
