// SPDX-License-Identifier: Apache-2.0
package ca.unimatrix01.lcards.voiceskin;

import java.util.Collections;
import java.util.Locale;
import java.util.Map;
import me.jxl.kiosk.plugins.PluginHost;

/**
 * Who is talking, from Kiosk Satellite Ground Control's Voice Match. Kiosk
 * Satellite's own overlay shows the speaker, but voice.text carries no speaker
 * for plugins (SDK as of 2026-12), so this follows the kiosk's Speaker sensor
 * through the ha.entity feed: Ground Control sets it about a second into a
 * command and Kiosk Satellite empties it when a command starts. The id is the
 * "Speaker sensor" setting, else sensor.<kiosk name>_speaker.
 *
 * A speaker in voice.text (name and color), should Kiosk Satellite add one,
 * wins over the sensor. A colour that comes with the name (Ground Control's
 * colour for the person) is used; otherwise the view uses the Speaker colour
 * role. The name is cleared when a turn starts, and the sensor is ignored while
 * idle, so a name from an earlier turn never shows.
 *
 * Plugin worker thread; the view reads SkinState.speaker and speakerColor.
 */
final class SpeakerLink {
    private final SkinState state;
    private PluginHost host;
    private int generation;
    private boolean active;
    private boolean show = true;
    /** The "Speaker sensor" setting; empty: derived from the kiosk's name. */
    private String setting = "";
    /** The entity followed now, or null. */
    private String entity;
    private String voiceState = "idle";
    /** voice.text gave a speaker this turn: the sensor is not needed. */
    private boolean fromText;

    SpeakerLink(SkinState state) {
        this.state = state;
    }

    synchronized void attach(PluginHost host) {
        this.host = host;
        generation++;
    }

    synchronized void configure(boolean show, String sensor) {
        String next = sensor == null ? "" : sensor.trim();
        if (show == this.show && next.equals(setting)) return;
        this.show = show;
        setting = next;
        if (active) follow();
    }

    /** Follow the speaker while the skin is picked. */
    synchronized void setActive(boolean on) {
        if (host == null || on == active) return;
        active = on;
        follow();
    }

    synchronized void stop() {
        host = null;
        generation++;
        active = false;
        entity = null;
        set("", null);
    }

    /** The voice state changed: a new turn starts with nobody named yet. */
    synchronized void onVoiceState(String next) {
        boolean starts = "listening".equals(next) && !"listening".equals(voiceState);
        voiceState = next == null ? "idle" : next;
        if (starts) {
            fromText = false;
            set("", null);
        }
    }

    /** voice.text: a speaker there (a future Kiosk Satellite) wins over the sensor. */
    synchronized void onVoiceText(Map<?, ?> text) {
        Object speaker = text.get("speaker");
        if (!(speaker instanceof Map)) return;
        Object name = ((Map<?, ?>) speaker).get("name");
        if (!(name instanceof String) || ((String) name).trim().isEmpty()) return;
        fromText = true;
        set(show ? ((String) name).trim() : "", colour(((Map<?, ?>) speaker).get("color")));
    }

    /** Events for this link; returns whether it was one. */
    synchronized boolean onEvent(String event, Map<String, Object> payload) {
        if (entity == null || !("ks.ha.entity." + entity).equals(event)) return false;
        if (!active || !show || fromText || "idle".equals(voiceState)) return true;
        Object value = "available".equals(payload.get("status")) ? payload.get("state") : null;
        String name = value instanceof String ? ((String) value).trim() : "";
        if (name.equals("unknown") || name.equals("unavailable")) name = "";
        Object attributes = payload.get("attributes");
        Integer color = null;
        if (attributes instanceof Map) {
            Map<?, ?> a = (Map<?, ?>) attributes;
            color = colour(a.get("color") != null ? a.get("color") : a.get("colour"));
        }
        set(name, name.isEmpty() ? null : color);
        return true;
    }

    /** The entity id for a kiosk name: sensor.<name as an id>_speaker. */
    static String sensorFor(String kioskName) {
        if (kioskName == null) return null;
        String slug = kioskName.trim().toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "_").replaceAll("^_+|_+$", "");
        return slug.isEmpty() ? null : "sensor." + slug + "_speaker";
    }

    /** #RRGGBB as an opaque colour, or null. */
    static Integer colour(Object value) {
        return SkinConfig.parseColour(value);
    }

    private void follow() {
        unfollow();
        if (!active || !show) {
            set("", null);
            return;
        }
        if (!setting.isEmpty()) {
            watch(setting);
            return;
        }
        int current = generation;
        try {
            host.executeCommand("getDeviceInfo", Collections.<String, Object>emptyMap(), (ok, data, error) -> {
                synchronized (SpeakerLink.this) {
                    if (current != generation || !active || !show || !setting.isEmpty() || entity != null) return;
                    Object name = ok && data instanceof Map ? ((Map<?, ?>) data).get("name") : null;
                    String id = sensorFor(name instanceof String ? (String) name : null);
                    if (id != null) watch(id);
                }
            });
        } catch (UnsupportedOperationException olderHost) {
            // No device name: only a Speaker sensor setting can name the entity.
        }
    }

    private void watch(String id) {
        if (!id.matches("sensor\\.[a-z0-9_]+")) {
            log("Speaker sensor " + id + " is not a sensor id: who is talking is not shown");
            return;
        }
        try {
            host.subscribe("ha.entity." + id);
            entity = id;
        } catch (IllegalArgumentException | UnsupportedOperationException refused) {
            log("Speaker sensor not followed (" + refused.getMessage() + ")");
        }
    }

    private void unfollow() {
        if (entity == null || host == null) return;
        try {
            host.unsubscribe("ha.entity." + entity);
        } catch (IllegalArgumentException | UnsupportedOperationException ignored) {
            // Nothing was subscribed.
        }
        entity = null;
    }

    private void set(String name, Integer color) {
        if (name.equals(state.speaker) && java.util.Objects.equals(color, state.speakerColor)) return;
        state.speaker = name;
        state.speakerColor = color;
        state.changed();
    }

    private void log(String message) {
        if (host != null) host.log(message);
    }
}
