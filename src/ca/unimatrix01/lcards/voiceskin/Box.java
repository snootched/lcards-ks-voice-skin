// SPDX-License-Identifier: Apache-2.0
package ca.unimatrix01.lcards.voiceskin;

/** A slot's box in dp. rot: a module drawn a quarter turn (see Modules.turns). */
final class Box {
    final float x, y, w, h;
    final boolean rot;

    Box(float x, float y, float w, float h) {
        this(x, y, w, h, false);
    }

    Box(float x, float y, float w, float h, boolean rot) {
        this.x = x;
        this.y = y;
        this.w = w;
        this.h = h;
        this.rot = rot;
    }
}
