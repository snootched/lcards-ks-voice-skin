// SPDX-License-Identifier: Apache-2.0
package ca.unimatrix01.lcards.voiceskin;

/**
 * The colours the skin draws with, by role (the roles of preview/kit.js):
 * structure and structure2 for sweeps and bars, dark for inactive blocks,
 * emphasis for the accent, data and data2 for live readings, text for the
 * conversation, alert for the warning end of a band. listen and speak colour
 * the voice level while the user speaks and while the assistant speaks (data
 * and data2 unless a setting picks others). DEFAULT matches LCARdS's
 * green-alert palette until the skin reads the dashboard's own colours.
 */
final class Palette {
    final int structure;
    final int structure2;
    final int dark;
    final int emphasis;
    final int data;
    final int data2;
    final int text;
    final int alert;
    final int listen;
    final int speak;

    Palette(int structure, int structure2, int dark, int emphasis, int data, int data2, int text, int alert) {
        this(structure, structure2, dark, emphasis, data, data2, text, alert, data, data2);
    }

    Palette(int structure, int structure2, int dark, int emphasis, int data, int data2, int text, int alert, int listen, int speak) {
        this.structure = structure;
        this.structure2 = structure2;
        this.dark = dark;
        this.emphasis = emphasis;
        this.data = data;
        this.data2 = data2;
        this.text = text;
        this.alert = alert;
        this.listen = listen;
        this.speak = speak;
    }

    /** The roles in setting order (SkinConfig.COLOURS), then listen and speak. */
    int[] values() {
        return new int[] {structure, structure2, dark, emphasis, data, data2, text, alert, listen, speak};
    }

    @Override public boolean equals(Object o) {
        if (!(o instanceof Palette)) return false;
        Palette p = (Palette) o;
        return structure == p.structure && structure2 == p.structure2 && dark == p.dark && emphasis == p.emphasis
            && data == p.data && data2 == p.data2 && text == p.text && alert == p.alert
            && listen == p.listen && speak == p.speak;
    }

    @Override public int hashCode() {
        return java.util.Arrays.hashCode(values());
    }

    /** LCARdS green-alert defaults (preview THEMES.lcards). */
    static final Palette DEFAULT = new Palette(0xFFFF6753, 0xFFFF977B, 0xFF2F3749, 0xFFFFB399, 0xFF9EA5BA, 0xFFFF977B, 0xFFDFE1E8, 0xFFDD4444);
}
