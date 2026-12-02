// SPDX-License-Identifier: Apache-2.0
package ca.unimatrix01.lcards.voiceskin;

import android.content.Context;
import android.view.View;
import me.jxl.kiosk.plugins.KsTheme;
import me.jxl.kiosk.plugins.OverlayFactory;

/**
 * Builds the skin view. KS may call create() again for the same overlay
 * (Activity restart, UI scale change), so all state lives in SkinState.
 */
final class SkinFactory implements OverlayFactory {
    private final SkinState state;
    private final boolean docked;

    SkinFactory(SkinState state, boolean docked) {
        this.state = state;
        this.docked = docked;
    }

    @Override public View create(Context context, KsTheme theme) {
        LcarsSkinView view = new LcarsSkinView(context, theme, state, docked);
        state.listener = () -> view.post(view::invalidate);
        return view;
    }

    @Override public void onThemeChanged(View view, KsTheme theme) {
        ((LcarsSkinView) view).restyle(theme);
    }

    @Override public void onDestroy(View view) {
        ((LcarsSkinView) view).stopDrawing();
    }
}
