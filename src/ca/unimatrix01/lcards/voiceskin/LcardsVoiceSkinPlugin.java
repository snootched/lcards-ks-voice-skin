// SPDX-License-Identifier: Apache-2.0
// Font loading (a variable font at a set weight, with a fallback below Android 8) follows Hovi by Ponderosa
// (dlarkinsponderosa/hovi-voice-skin, Apache-2.0).
package ca.unimatrix01.lcards.voiceskin;

import android.graphics.Typeface;
import android.os.Build;
import java.util.Map;
import me.jxl.kiosk.plugins.KioskPlugin;
import me.jxl.kiosk.plugins.PluginHost;

/** Kiosk Satellite entry point: a voice skin in the LCARdS style. */
public final class LcardsVoiceSkinPlugin implements KioskPlugin {
    static final String FONT_ASSET = "fonts/Antonio-wght.ttf";
    private final SkinController skin = new SkinController();

    @Override public void start(PluginHost host, Map<String, Object> settings) {
        loadFont(host);
        // The Font setting's LCARdS font replaces Antonio; null typefaces bring Antonio back.
        Typeface antonio = Kit.regular, antonioMedium = Kit.medium;
        Kit.designRegular = antonio;
        Kit.designMedium = antonioMedium;
        skin.font.loader = (file) -> Typeface.createFromFile(file);
        skin.font.sink = (regular, medium, scale) -> {
            Kit.regular = regular instanceof Typeface ? (Typeface) regular : antonio;
            Kit.medium = medium instanceof Typeface ? (Typeface) medium : antonioMedium;
            Kit.fontScale = scale;
        };
        skin.configure(SkinConfig.from(settings));
        skin.start(host);
    }

    @Override public void configure(Map<String, Object> settings) {
        skin.configure(SkinConfig.from(settings));
    }

    @Override public void execute(String command, Map<String, Object> arguments) {}

    @Override public void onEvent(String event, Map<String, Object> payload) {
        skin.onEvent(event, payload);
    }

    @Override public void stop() {
        skin.stop();
    }

    /**
     * Antonio (OFL) from the package at weights 400 and 500 (a variable font);
     * the system font when the asset or Typeface isn't there.
     */
    private static void loadFont(PluginHost host) {
        try {
            String path = host.assetPath(FONT_ASSET);
            if (Build.VERSION.SDK_INT >= 26) {
                Kit.regular = new Typeface.Builder(path).setFontVariationSettings("'wght' 400").build();
                Kit.medium = new Typeface.Builder(path).setFontVariationSettings("'wght' 500").build();
            } else {
                Kit.regular = Typeface.createFromFile(path);
                Kit.medium = Typeface.create(Kit.regular, Typeface.BOLD);
            }
        } catch (RuntimeException | LinkageError unavailable) {
            host.log("Antonio not loaded, using the system font: " + unavailable);
        }
    }
}
