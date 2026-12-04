// SPDX-License-Identifier: Apache-2.0
// The appearance fields (background, textScale, reactive) are declared as in Hovi by Ponderosa
// (dlarkinsponderosa/hovi-voice-skin, Apache-2.0).
package ca.unimatrix01.lcards.voiceskin;

/**
 * The turn as the view reads it. Written on the plugin worker, read on the
 * main thread; every field is volatile and the view reads a field once per
 * frame. A view that exists asks to be told about changes with {@link #listener}.
 */
final class SkinState {
    volatile String voiceState = "idle";
    volatile float level;
    volatile String command = "";
    volatile String answer = "";
    /** The tools the assistant ran this turn, oldest first (immutable). */
    volatile java.util.List<String> tools = java.util.Collections.emptyList();
    volatile boolean announcement;
    /** Kiosk Satellite says the answer is still arriving; null when it doesn't say. */
    volatile Boolean streaming;
    /** Appearance settings from Voice Satellite. */
    volatile String theme = "auto";
    /** Backdrop opacity; null for the skin's default. */
    volatile Float background;
    volatile float textScale = 1;
    volatile boolean reactive = true;
    /** Who is talking (Ground Control Voice Match), empty when nobody known; see SpeakerLink. */
    volatile String speaker = "";
    /** Ground Control's colour for the speaker, or null to use the Speaker colour role. */
    volatile Integer speakerColor;
    /** The plugin settings (look, presets, slots). */
    volatile SkinConfig config = SkinConfig.DEFAULT;
    /** The colours drawn now. */
    volatile Palette palette = Palette.DEFAULT;
    /** Writes to the plugin's log (the host's), or null once stopped. */
    volatile java.util.function.Consumer<String> log;
    /** Called (on the worker) when text or appearance changed; the view posts itself a refresh. */
    volatile Runnable listener;

    void changed() {
        Runnable current = listener;
        if (current != null) current.run();
    }

    /**
     * Just the conversation: what a turn (or a preview) puts on screen. The palette, the
     * Kiosk Satellite appearance, the listener and the log stay.
     */
    void clearTurn() {
        voiceState = "idle";
        level = 0;
        command = answer = "";
        tools = java.util.Collections.emptyList();
        announcement = false;
        streaming = null;
    }

    /** Everything, when the plugin stops. */
    void reset() {
        voiceState = "idle";
        level = 0;
        command = answer = "";
        tools = java.util.Collections.emptyList();
        announcement = false;
        streaming = null;
        theme = "auto";
        background = null;
        textScale = 1;
        reactive = true;
        speaker = "";
        speakerColor = null;
        palette = Palette.DEFAULT;
        listener = null;
        log = null;
    }
}
