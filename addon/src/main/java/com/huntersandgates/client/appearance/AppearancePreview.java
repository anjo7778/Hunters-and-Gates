package com.huntersandgates.client.appearance;

import com.huntersandgates.appearance.SansAppearance;
import com.huntersandgates.appearance.SansEffectTexture;
import net.minecraft.client.gui.GuiGraphics;

/** Shader-independent previews of the actual neutral effect textures. */
public final class AppearancePreview {
    private AppearancePreview() {}

    public enum Stage { IDLE, CHARGE, FIRE }

    /** Draws a tintable mask and restores the GUI color even if rendering fails. */
    public static void mask(GuiGraphics graphics, SansEffectTexture texture,
                            int x, int y, int width, int height, int argb) {
        int sourceWidth = switch (texture) {
            case BEAM_PROFILE, TRAIL -> 128;
            case SPARK -> 32;
            default -> 64;
        };
        int sourceHeight = switch (texture) {
            case BEAM_PROFILE, TRAIL, SPARK -> 32;
            default -> 64;
        };
        graphics.setColor((argb >> 16 & 255) / 255f, (argb >> 8 & 255) / 255f,
                (argb & 255) / 255f, (argb >>> 24) / 255f);
        try {
            graphics.blit(texture.location(), x, y, width, height, 0f, 0f,
                    sourceWidth, sourceHeight, sourceWidth, sourceHeight);
        } finally {
            graphics.setColor(1f, 1f, 1f, 1f);
        }
    }

    public static void scene(GuiGraphics g, SansAppearance p, Stage stage,
                             int x, int y, int w, int h) {
        g.fill(x, y, x+w, y+h, 0xFF080B12);
        g.renderOutline(x, y, w, h, 0xFF344153);
        g.enableScissor(x+1, y+1, x+w-1, y+h-1);
        try {
            int cx = x + w/3, cy = y + h*2/5;
            int radius = Math.max(16, Math.min(w/4, h/3));
            mask(g, SansEffectTexture.AURA, cx-radius*2, cy-radius*2, radius*4, radius*4,
                    p.opaqueArgb(SansAppearance.Channel.AURA));
            if (stage == Stage.FIRE) {
                int start = cx + radius/3;
                int length = x+w-start;
                mask(g, SansEffectTexture.BEAM_PROFILE, start, cy-radius, length, radius*2,
                        p.glowArgb(SansAppearance.Channel.BEAM_GLOW));
                mask(g, SansEffectTexture.BEAM_PROFILE, start, cy-radius/3, length, Math.max(4,radius*2/3),
                        p.readableBeamCoreArgb());
            }
            // A clearly schematic material swatch, not a replacement skull mesh.
            int s = Math.max(12, radius);
            g.fill(cx-s/2, cy-s/2, cx+s/2, cy+s/2, p.opaqueArgb(SansAppearance.Channel.SKULL));
            g.renderOutline(cx-s/2, cy-s/2, s, s, 0xFF788191);
            mask(g, SansEffectTexture.EYE_FLARE, cx-s/2, cy-s/2, s, s,
                    p.glowArgb(SansAppearance.Channel.EYE));
            if (stage != Stage.IDLE) {
                mask(g, SansEffectTexture.CHARGE, cx, cy-radius/2, radius, radius,
                        p.glowArgb(SansAppearance.Channel.CHARGE));
            }
            int lowerY=y+h-20;
            g.fill(x+7,lowerY+5,x+w/4,lowerY+11,p.opaqueArgb(SansAppearance.Channel.BONE));
            g.renderOutline(x+7,lowerY+5,Math.max(1,w/4-7),6,p.opaqueArgb(SansAppearance.Channel.BONE_GLOW));
            mask(g, SansEffectTexture.SOUL,x+w/3,lowerY,18,18,p.glowArgb(SansAppearance.Channel.SOUL));
            mask(g, SansEffectTexture.TRAIL,x+w/2,lowerY,x+w-x-w/2-6,18,p.glowArgb(SansAppearance.Channel.SHORTCUT));
        } finally {
            g.disableScissor();
        }
    }
}
